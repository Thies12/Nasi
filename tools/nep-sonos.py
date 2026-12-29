#!/usr/bin/env python3
"""Nep-Sonos om het casten van Nasi met de emulator te proberen. Alleen de standaardbibliotheek.

Doet de SOAP-acties die de app gebruikt, telt de tijd echt af en haalt elk nummer op om type, range en grootte
te controleren. Typ tijdens het draaien: takeover, group, pause, play, stop, volume 30, status of quit.

Gebruik:
    python tools/nep-sonos.py [--port 1400] [--duration 20] [--refuse flac]
    adb forward tcp:47802 tcp:47802
    gradlew assembleDebug -Pnasi.sonosTest=10.0.2.2:1400 -Pnasi.tvServe=127.0.0.1:47802
"""
import argparse
import re
import struct
import sys
import threading
import time
import urllib.request
import xml.etree.ElementTree as ElementTree
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from xml.sax.saxutils import escape

UUID = "RINCON_NEPSPEAKER"
ROOM = "Nepkamer"
PLAYS = {"audio/mpeg", "audio/mp4", "audio/aac", "audio/flac", "audio/wav", "audio/ogg"}
MAX_FILE = 500 * 1024 * 1024
OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}))


class Refused(Exception):
    def __init__(self, code, reason):
        super().__init__(reason)
        self.code = code


def fetch(url, method="GET", headers=None):
    request = urllib.request.Request(url, method=method, headers=headers or {})
    with OPENER.open(request, timeout=20) as response:
        return response.status, response.headers, response.read(MAX_FILE)


def duration_of(data):
    """Seconden, als dat makkelijk uit het bestand te halen is."""
    if data[:4] == b"RIFF" and len(data) > 44:
        rate = struct.unpack("<I", data[28:32])[0]
        return len(data) / rate if rate else None
    if data[:4] == b"fLaC" and len(data) > 26:
        bits = int.from_bytes(data[18:26], "big")
        rate, samples = bits >> 44, bits & (2 ** 36 - 1)
        return samples / rate if rate else None
    start = 0
    if data[:3] == b"ID3" and len(data) > 10:
        start = 10 + sum((byte & 127) << (7 * (3 - i)) for i, byte in enumerate(data[6:10]))
    if len(data) > start + 4 and data[start] == 0xFF and data[start + 1] & 0xFE == 0xFA:
        rates = [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0]
        rate = rates[data[start + 2] >> 4]
        return (len(data) - start) * 8 / (rate * 1000) if rate else None
    return None


def check_link(url, metadata, refuse):
    """Haalt het nummer op zoals een speaker dat doet; geeft titel en duur, of weigert."""
    didl = ElementTree.fromstring(metadata)
    names = {element.tag.split("}")[-1]: element for element in didl.iter()}
    title = names["title"].text if "title" in names else "(zonder titel)"
    wanted = names["res"].get("protocolInfo").split(":")[2]
    extension = url.rsplit("/", 1)[-1].rsplit(".", 1)[-1].lower()
    if "." not in url.rsplit("/", 1)[-1]:
        raise Refused(714, "adres zonder extensie")
    if wanted not in PLAYS or extension in refuse:
        raise Refused(714, "type %s (.%s) wordt geweigerd" % (wanted, extension))
    try:
        _, head, _ = fetch(url, "HEAD")
        status, part, first = fetch(url, headers={"Range": "bytes=0-1023"})
        _, _, data = fetch(url)
    except OSError as error:
        raise Refused(716, "niet op te halen: %s" % error)
    size = int(head.get("Content-Length", -1))
    if head.get("Content-Type") != wanted:
        raise Refused(714, "type %s, maar de server zegt %s" % (wanted, head.get("Content-Type")))
    if size <= 0 or len(data) != size:
        raise Refused(716, "grootte %s klopt niet met %s ontvangen" % (size, len(data)))
    expected = "bytes 0-%d/%d" % (min(1024, size) - 1, size)
    if status != 206 or part.get("Content-Range") != expected or first != data[:1024]:
        raise Refused(716, "range klopt niet")
    art = names.get("albumArtURI")
    cover = "geen hoes"
    if art is not None and art.text:
        try:
            cover = "hoes %d bytes" % len(fetch(art.text)[2])
        except OSError:
            cover = "hoes niet op te halen"
    print("  goed: %s (%s, %d bytes, range klopt, %s)" % (title, wanted, size, cover), flush=True)
    return title, duration_of(data)


class Speaker:
    def __init__(self, options):
        self.options = options
        self.lock = threading.RLock()
        self.uri = self.next = self.title = self.next_title = ""
        self.duration = self.next_duration = 0.0
        self.state = "STOPPED"
        self.played = 0.0
        self.since = 0.0
        self.volume = 20

    def position(self):
        running = time.monotonic() - self.since if self.state == "PLAYING" else 0
        return self.played + running

    def tick(self):
        """Is het nummer uit, dan door naar het volgende of stil."""
        with self.lock:
            while self.state == "PLAYING" and self.position() >= self.duration:
                over = self.position() - self.duration
                if not self.next:
                    self.state, self.played = "STOPPED", 0.0
                    print("Uit, niets klaargezet.", flush=True)
                    return
                self.uri, self.title, self.duration = self.next, self.next_title, self.next_duration
                self.next = ""
                self.played, self.since = over, time.monotonic()
                print("Zonder pauze verder: %s" % self.title, flush=True)

    def load(self, url, metadata):
        title, found = check_link(url, metadata, self.options.refuse)
        return url, title, self.options.duration or found or 60.0

    def action(self, name, arguments):
        if name in ("SetAVTransportURI", "SetNextAVTransportURI"):
            current = name == "SetAVTransportURI"
            prefix = "Current" if current else "Next"
            # Ophalen buiten het slot, zodat de app intussen kan blijven vragen.
            url, title, duration = self.load(arguments[prefix + "URI"], arguments[prefix + "URIMetaData"])
            with self.lock:
                if current:
                    self.uri, self.title, self.duration = url, title, duration
                    self.next, self.state, self.played = "", "STOPPED", 0.0
                else:
                    self.next, self.next_title, self.next_duration = url, title, duration
            return {}
        self.tick()
        with self.lock:
            return self.control(name, arguments)

    def control(self, name, arguments):
        if name == "GetPositionInfo":
            return {"TrackURI": self.uri, "RelTime": clock(self.position()), "TrackDuration": clock(0 if self.options.no_duration else self.duration)}
        if name == "GetTransportInfo":
            return {"CurrentTransportState": self.state, "CurrentTransportStatus": "OK", "CurrentSpeed": "1"}
        if name == "GetGroupVolume":
            return {"CurrentVolume": str(self.volume)}
        if name == "GetZoneGroupState":
            location = "http://127.0.0.1:%d/xml/device_description.xml" % self.options.port
            return {"ZoneGroupState": (
                '<ZoneGroupState><ZoneGroups><ZoneGroup Coordinator="%s" ID="nep">'
                '<ZoneGroupMember UUID="%s" ZoneName="%s" Location="%s"/>'
                '</ZoneGroup></ZoneGroups></ZoneGroupState>') % (UUID, UUID, ROOM, location)}
        if name == "Play":
            if not self.uri:
                raise Refused(701, "niets geladen")
            if self.state != "PLAYING":
                self.state, self.since = "PLAYING", time.monotonic()
        elif name == "Pause":
            self.played, self.state = self.position(), "PAUSED_PLAYBACK"
        elif name == "Stop":
            self.played, self.state = 0.0, "STOPPED"
        elif name == "Seek":
            if arguments.get("Unit") != "REL_TIME" or not re.fullmatch(r"\d+:\d\d:\d\d", arguments["Target"]):
                raise Refused(711, "spoelen zo niet")
            hours, minutes, seconds = (int(part) for part in arguments["Target"].split(":"))
            self.played, self.since = hours * 3600 + minutes * 60 + seconds, time.monotonic()
        elif name == "SetGroupVolume":
            self.volume = max(0, min(100, int(arguments["DesiredVolume"])))
        elif name != "SnapshotGroupVolume":
            raise Refused(401, "onbekende actie")
        print("%s (volume %d, %s)" % (name, self.volume, self.state), flush=True)
        return {}

    def command(self, words):
        """Wat iemand anders met de speaker kan doen."""
        self.tick()
        with self.lock:
            if words[0] == "takeover":
                self.uri, self.next, self.title = "x-sonos-spotify:iemand-anders", "", "iets anders"
                self.state, self.played, self.since, self.duration = "PLAYING", 0.0, time.monotonic(), 3600.0
            elif words[0] == "group":
                self.uri, self.next, self.state = "x-rincon:RINCON_ANDERE", "", "PLAYING"
                self.since, self.duration = time.monotonic(), 3600.0
            elif words[0] in ("pause", "play", "stop"):
                self.control(words[0].capitalize(), {})
            elif words[0] == "volume" and len(words) == 2 and words[1].isdigit():
                self.volume = min(100, int(words[1]))
            print("%s | %s | %s van %s | volume %d" % (
                self.state, self.title or "-", clock(self.position()), clock(self.duration), self.volume), flush=True)


def clock(seconds):
    total = int(max(0, seconds))
    return "%d:%02d:%02d" % (total // 3600, total // 60 % 60, total % 60)


def handler(speaker):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *arguments):
            pass

        def send(self, status, body):
            data = body.encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", 'text/xml; charset="utf-8"')
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Connection", "close")
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self):
            if self.path != "/xml/device_description.xml":
                return self.send(404, "")
            self.send(200, '<root xmlns="urn:schemas-upnp-org:device-1-0"><device><roomName>%s</roomName>'
                           "<UDN>uuid:%s</UDN></device></root>" % (ROOM, UUID))

        def do_POST(self):
            service, _, name = self.headers.get("SOAPACTION", "").strip('"').partition("#")
            body = self.rfile.read(min(int(self.headers.get("Content-Length", 0)), 1024 * 1024))
            envelope = '<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>%s</s:Body></s:Envelope>'
            try:
                call = next(e for e in ElementTree.fromstring(body).iter() if e.tag.split("}")[-1] == name)
                values = speaker.action(name, {child.tag.split("}")[-1]: child.text or "" for child in call})
            except Refused as error:
                print("  geweigerd (%d) bij %s: %s" % (error.code, name, error), flush=True)
                return self.send(500, envelope % (
                    "<s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail>"
                    "<UPnPError><errorCode>%d</errorCode></UPnPError></detail></s:Fault>" % error.code))
            inside = "".join("<%s>%s</%s>" % (key, escape(value), key) for key, value in values.items())
            self.send(200, envelope % ('<u:%sResponse xmlns:u="%s">%s</u:%sResponse>' % (name, service, inside, name)))

    return Handler


def main():
    parser = argparse.ArgumentParser(description="Nep-Sonos voor de emulator")
    parser.add_argument("--host", default="127.0.0.1", help="waarop geluisterd wordt (standaard alleen deze pc)")
    parser.add_argument("--port", type=int, default=1400)
    parser.add_argument("--duration", type=float, default=0, help="elk nummer duurt zoveel seconden")
    parser.add_argument("--refuse", action="append", default=[], help="extensie die geweigerd wordt, bijv. flac")
    parser.add_argument("--no-duration", action="store_true", help="meld geen duur, zoals een echte Sonos vaak doet")
    options = parser.parse_args()
    speaker = Speaker(options)
    server = ThreadingHTTPServer((options.host, options.port), handler(speaker))
    threading.Thread(target=server.serve_forever, daemon=True).start()
    print('Nep-Sonos "%s" op %s:%d' % (ROOM, options.host, options.port), flush=True)

    def clockwork():
        while True:
            time.sleep(0.5)
            speaker.tick()

    threading.Thread(target=clockwork, daemon=True).start()
    try:
        for line in sys.stdin:
            words = line.split()
            if words and words[0] == "quit":
                break
            if words:
                speaker.command(words)
        else:
            # Zonder toetsenbord (op de achtergrond gestart) gewoon doordraaien.
            threading.Event().wait()
    except KeyboardInterrupt:
        pass
    server.shutdown()


if __name__ == "__main__":
    main()
