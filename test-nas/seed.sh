#!/bin/sh
# Maakt kleine testbestanden. Gebruik: seed.sh <doelmap>
set -eu
ROOT="$1"
TMP=/tmp/seed
mkdir -p "$TMP" "$ROOT/testshare"

ff() { ffmpeg -hide_banner -loglevel error -y "$@"; }

picture() { # bestand, kleur1, kleur2, breedte x hoogte
    ff -f lavfi -i "gradients=s=$4:c0=$2:c1=$3:n=2:seed=$5:d=1" -frames:v 1 -q:v 3 "$1"
}

video() { # bestand, bron, seconden, toon
    ff -f lavfi -i "$2=size=640x360:rate=24:duration=$3" -f lavfi -i "sine=frequency=$4:duration=$3" \
        -c:v libx264 -preset veryfast -pix_fmt yuv420p -g 48 -c:a aac -b:a 64k -movflags +faststart -shortest "$1"
}

song() { # bestand, titel, artiest, album, toon, hoes
    ff -f lavfi -i "sine=frequency=$5:duration=45" -i "$6" -map 0:a -map 1:v \
        -c:a libmp3lame -b:a 96k -c:v copy -id3v2_version 3 \
        -metadata title="$2" -metadata artist="$3" -metadata album="$4" -disposition:v attached_pic "$1"
}

pdf() { # bestand: een geldige PDF van één pagina
    text="BT /F1 24 Tf 72 720 Td (Testdocument van Nasi) Tj ET"
    out="$1"
    printf '%%PDF-1.4\n' > "$out"
    o1=$(wc -c < "$out"); printf '1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n' >> "$out"
    o2=$(wc -c < "$out"); printf '2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n' >> "$out"
    o3=$(wc -c < "$out"); printf '3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n' >> "$out"
    o4=$(wc -c < "$out"); printf '4 0 obj << /Length %s >> stream\n%s\nendstream endobj\n' "${#text}" "$text" >> "$out"
    o5=$(wc -c < "$out"); printf '5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n' >> "$out"
    xref=$(wc -c < "$out"); printf 'xref\n0 6\n0000000000 65535 f \n' >> "$out"
    for offset in $o1 $o2 $o3 $o4 $o5; do printf '%010d 00000 n \n' "$offset" >> "$out"; done
    printf 'trailer << /Size 6 /Root 1 0 R >>\nstartxref\n%s\n%%%%EOF\n' "$xref" >> "$out"
}

picture "$TMP/cover1.jpg" 0x2CC4B2 0x10233F 600x600 1
picture "$TMP/cover2.jpg" 0xF2A65A 0x772F6F 600x600 2
picture "$TMP/cover3.jpg" 0x6C8EF5 0xE7F0A8 600x600 3

P1="$ROOT/persoon1"
mkdir -p "$P1/Foto's/Zomer 2026/Strand" "$P1/Foto's/Veel foto's" "$P1/Video's" "$P1/Muziek/Zomeravond" \
         "$P1/Muziek/Wintertijd" "$P1/Documenten/Café & reizen/Niveau 2/Niveau 3"

picture "$P1/Foto's/Zomer 2026/Zonsondergang.jpg" 0xFF7A3D 0x3A1C71 1600x1067 4
picture "$P1/Foto's/Zomer 2026/Zee en lucht.jpg" 0x1FA2FF 0xA6FFCB 1600x1067 5
picture "$P1/Foto's/Zomer 2026/Bos.jpg" 0x0F5E3A 0xD4E157 1067x1600 6
picture "$P1/Foto's/Zomer 2026/Strand/Schelpen #1.jpg" 0xF6D365 0xFDA085 1600x1067 7
picture "$P1/Foto's/Zomer 2026/Strand/100% zon.jpg" 0xFFF1A8 0xFF5E62 1600x900 8
picture "$P1/Foto's/Zomer 2026/Strand/Één golfje.jpg" 0x0093E9 0x80D0C7 1600x1067 9
touch -d '2026-07-14 12:00' "$P1/Foto's/Zomer 2026/"*.jpg "$P1/Foto's/Zomer 2026/Strand/"*.jpg
i=1
while [ "$i" -le 200 ]; do
    hue=$(printf '%02x%02x%02x' $(( (i * 37) % 256 )) $(( (i * 67) % 256 )) $(( (i * 97) % 256 )))
    picture "$P1/Foto's/Veel foto's/foto $i.jpg" "0x$hue" 0x1A2124 480x360 "$i"
    touch -d "2026-0$(( 1 + i % 5 ))-10 10:$(printf '%02d' $(( i % 60 )))" "$P1/Foto's/Veel foto's/foto $i.jpg"
    i=$(( i + 1 ))
done

video "$P1/Video's/Vakantiefilm.mp4" testsrc2 60 440
video "$P1/Video's/Verjaardag #2.mp4" testsrc 30 523
video "$P1/Video's/Kleuren 100%.mp4" smptebars 20 330

song "$P1/Muziek/Zomeravond/01 Warme wind.mp3" "Warme wind" "De Testers" "Zomeravond" 392 "$TMP/cover1.jpg"
song "$P1/Muziek/Zomeravond/02 Laat licht.mp3" "Laat licht" "De Testers" "Zomeravond" 440 "$TMP/cover1.jpg"
song "$P1/Muziek/Zomeravond/03 Café de nuit.mp3" "Café de nuit" "Zoë & Band" "Zomeravond" 494 "$TMP/cover2.jpg"
song "$P1/Muziek/Wintertijd/Sneeuw.mp3" "Sneeuw" "Noord" "Wintertijd" 262 "$TMP/cover3.jpg"

printf 'Boodschappen:\n- rijst\n- sambal\n' > "$P1/Documenten/Café & reizen/Lijstje één.txt"
printf 'Diep verstopt.\n' > "$P1/Documenten/Café & reizen/Niveau 2/Niveau 3/diep.txt"
pdf "$P1/Documenten/Handleiding test.pdf"
printf 'Alleen voor persoon1.\n' > "$P1/geheim-persoon1.txt"

for n in 2; do
    P="$ROOT/persoon$n"
    mkdir -p "$P/Foto's" "$P/Documenten"
    picture "$P/Foto's/Mijn foto $n.jpg" 0x2CC4B2 0x3A1C71 1200x800 "$n"
    printf 'Van persoon%s.\n' "$n" > "$P/Documenten/van-persoon$n.txt"
done

G="$ROOT/testshare"
mkdir -p "$G/Albums" "$G/Films" "$G/Muziek"
picture "$G/Albums/Allemaal samen.jpg" 0xF857A6 0xFF5858 1600x1067 11
picture "$G/Albums/De tuin.jpg" 0x56AB2F 0xA8E063 1600x1067 12
video "$G/Films/Film.mp4" testsrc2 40 587
song "$G/Muziek/Ons liedje.mp3" "Ons liedje" "Samen" "Thuis" 349 "$TMP/cover2.jpg"
printf 'Welkom op de testmap.\n' > "$G/Lees mij.txt"
rm -rf "$TMP"
