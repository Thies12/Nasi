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

# ---- Een wat grotere, verzonnen verzameling om het zoeken en bladeren te proberen ----
ff -f lavfi -i "sine=frequency=330:duration=8" -i "$TMP/cover1.jpg" -map 0:a -map 1:v -c:a libmp3lame -b:a 32k \
    -c:v copy -id3v2_version 3 -disposition:v attached_pic "$TMP/base1.mp3"
ff -f lavfi -i "sine=frequency=392:duration=8" -i "$TMP/cover2.jpg" -map 0:a -map 1:v -c:a libmp3lame -b:a 32k \
    -c:v copy -id3v2_version 3 -disposition:v attached_pic "$TMP/base2.mp3"
ff -f lavfi -i "sine=frequency=262:duration=8" -i "$TMP/cover3.jpg" -map 0:a -map 1:v -c:a libmp3lame -b:a 32k \
    -c:v copy -id3v2_version 3 -disposition:v attached_pic "$TMP/base3.mp3"
ff -i "$TMP/base1.mp3" -map 0:a -c copy -map_metadata -1 "$TMP/kaal.mp3"

tagged() { # bestand, titel, artiest, albumartiest, album, nummer, jaar, basis
    ff -i "$TMP/base$8.mp3" -map 0 -c copy -id3v2_version 3 -metadata title="$2" -metadata artist="$3" \
        -metadata album_artist="$4" -metadata album="$5" -metadata track="$6" -metadata date="$7" "$1"
}

ADJ="Blauwe Stille Gouden Wilde Zachte Verre Lege Nieuwe Oude Zilveren Kleine Grote Koude Warme Lichte Donkere Snelle Trage Rode Groene"
NOUN="Haven Duinen Lantaarn Regen Brug Tuin Trein Rivier Schaduw Meeuw Toren Zomer Nacht Kade Wolk Vuurtoren Appel Kompas Sneeuwvlok Fiets Molen Eiland Spiegel Deur Koffer Ladder Vlieger Klok Schelp Kaars Veer Anker Bloesem Kiezel Orkest Paraplu Sleutel Heuvel Polder Ballon"
word() { pick=$2; eval "set -- \$$1"; shift $(( pick % $# )); printf '%s' "$1"; }

BANDS="De Lantaarns|Mara Veldhuis|Zoë Lindenhof|Noordwester|Bram & de Buren|Céline Dufour|Het Kadeorkest|Jorik Sandman|Los Faroles|Anouk Zilverberg|De Kompasjongens|Fenna Waard|Björn Ekström|Tuinfeest|Sami El Hadri|De Nachttrein|Lotte Morgenster|Grijze Reiger|Renée Ruisdaal|Duinpan|Mickey Oranje|Señor Pelícano|De Vrolijke Sluis|Yara Blom|Kees Kliffhanger|Winterkoninkjes|Amélie Roos|Dorus Dijkman|Paarse Polder|Iris van Schelp|De Zeven Ankers|Tobias Wolkers|Mémoire|Hanne Koraal|Vliegerclub|Oscar Lindgren|Sterre Sloep|De Molenaars|Nadia Nachtegaal|Ruben Regenboog|Klaproos|François Meunier"
n=0; a=0
oldIFS=$IFS; IFS='|'
for band in $BANDS; do
    IFS=$oldIFS
    for record in 1 2; do
        a=$(( a + 1 ))
        album="$(word ADJ $(( a * 3 + 1 ))) $(word NOUN $a)"
        dir="$P1/Muziek/$band/$album"
        mkdir -p "$dir"
        for t in 1 2 3 4 5 6 7 8; do
            n=$(( n + 1 ))
            title="$(word ADJ $(( n / 40 + n ))) $(word NOUN $n)"
            file="$dir/0$t $title.mp3"
            # Elk zevende album zonder gegevens: dan moeten de mappen en namen het doen.
            if [ $(( a % 7 )) -eq 0 ]; then
                cp "$TMP/kaal.mp3" "$file"
            else
                tagged "$file" "$title" "$band" "$band" "$album" "$t" $(( 2001 + a % 24 )) $(( 1 + a % 3 ))
            fi
        done
    done
    IFS='|'
done
IFS=$oldIFS
for c in 1 2 3; do
    album="Zomerhits van de Kade $c"
    mkdir -p "$P1/Muziek/Verzamelalbums/$album"
    t=0
    for singer in "Mara Veldhuis" "Jorik Sandman" "Yara Blom" "Tobias Wolkers" "Klaproos" "Fenna Waard"; do
        t=$(( t + 1 ))
        tagged "$P1/Muziek/Verzamelalbums/$album/0$t lied.mp3" "Kadelied $c-$t" "$singer" "Diverse artiesten" "$album" "$t" 2024 "$c"
    done
done

video "$TMP/kort.mp4" testsrc2 6 300
video "$TMP/kort2.mp4" smptebars 6 500
mkdir -p "$G/Films" "$G/Series" "$P1/Video's/Eigen opnames"
i=0
while [ "$i" -lt 60 ]; do
    title="De $(word ADJ $(( i / 3 + i ))) $(word NOUN $i)"
    year=$(( 1990 + i % 34 ))
    dots=$(printf '%s' "$title" | tr ' ' '.')
    case $(( i % 4 )) in
        0) name="$dots.$year.1080p.x264.mp4" ;;
        1) name="$title ($year).mp4" ;;
        2) name="$(printf '%s' "$title" | tr ' ' '_')_${year}_BluRay.mp4" ;;
        3) name="$dots.$year.720p.WEB-DL.NLsubs.mp4" ;;
    esac
    cp "$TMP/kort.mp4" "$G/Films/$name"
    i=$(( i + 1 ))
done

episode() { cp "$TMP/kort2.mp4" "$1"; }
s=1
while [ "$s" -le 2 ]; do
    d="$G/Series/De Vuurtorenwachter/Seizoen $s"; mkdir -p "$d"
    e=1; while [ "$e" -le 6 ]; do episode "$d/De.Vuurtorenwachter.S0${s}E0$e.720p.mp4"; e=$(( e + 1 )); done
    d="$G/Series/Noorderlicht/Season $s"; mkdir -p "$d"
    e=1; while [ "$e" -le 8 ]; do episode "$d/0$e - $(word NOUN $(( s * 10 + e ))).mp4"; e=$(( e + 1 )); done
    d="$G/Series/Buren op de Kade/S0$s"; mkdir -p "$d"
    e=1; while [ "$e" -le 5 ]; do episode "$d/Buren op de Kade ${s}x0$e.mp4"; e=$(( e + 1 )); done
    s=$(( s + 1 ))
done
d="$G/Series/Het Kompas"; mkdir -p "$d"
e=1; while [ "$e" -le 6 ]; do episode "$d/Het Kompas S01E0$e.mp4"; e=$(( e + 1 )); done
d="$G/Series/Polderrecherche/Seizoen 1"; mkdir -p "$d"
e=1; while [ "$e" -le 4 ]; do episode "$d/Aflevering $e.mp4"; e=$(( e + 1 )); done

stamped() { # bron, doel, jjjj, mm, dd
    cp "$1" "$2"
    touch -d "$3-$4-$5 12:00" "$2"
}
for d in 3 9 17; do
    stamped "$TMP/kort.mp4" "$P1/Video's/Eigen opnames/VID_202406$(printf '%02d' $d)_1530$(printf '%02d' $d).mp4" 2024 06 "$d"
done

i=1
while [ "$i" -le 24 ]; do
    hue=$(printf '%02x%02x%02x' $(( (i * 83) % 256 )) $(( (i * 29) % 256 )) $(( (i * 151) % 256 )))
    other=$(printf '%02x%02x%02x' $(( (i * 41) % 256 )) $(( (i * 113) % 256 )) $(( (i * 59) % 256 )))
    picture "$TMP/pool$i.jpg" "0x$hue" "0x$other" 480x360 "$i"
    i=$(( i + 1 ))
done
i=0
for year in 2021 2022 2023 2024 2025; do
    for month in 01 02 03 04 05 06 07 08 09 10 11 12; do
        dir="$P1/Foto's/$year"; mkdir -p "$dir"
        k=1
        while [ "$k" -le 25 ]; do
            i=$(( i + 1 ))
            day=$(printf '%02d' $(( 1 + k )))
            case $(( k % 5 )) in
                0) name="vakantie $month-$k.jpg" ;;
                *) name="IMG_$year$month${day}_10$(printf '%02d' $k)00.jpg" ;;
            esac
            stamped "$TMP/pool$(( 1 + i % 24 )).jpg" "$dir/$name" "$year" "$month" "$day"
            k=$(( k + 1 ))
        done
    done
done

mkdir -p "$P1/Documenten/Administratie" "$G/Documenten"
for name in "Factuur zonnepanelen" "Verzekering fiets" "Garantie wasmachine" "Jaaroverzicht 2024"; do
    pdf "$P1/Documenten/Administratie/$name.pdf"
done
pdf "$G/Documenten/Huisregels.pdf"
printf 'Melk\nBrood\n' > "$G/Documenten/Boodschappenlijst.txt"
rm -rf "$TMP"
