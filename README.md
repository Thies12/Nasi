# Nasi

App voor Android (telefoon en tablet, Android 10 of nieuwer) en Windows (10 en 11, 64 bits) om bestanden op
een NAS met SMB te bekijken, te uploaden en te downloaden. Iedereen logt in met zijn eigen account op de NAS.

## Wat de app doet

- Op Android zit er een slot op de app: een pincode van 4 cijfers, of je vingerafdruk. Zolang je de
  app gebruikt blijft hij open; hij gaat op slot als je hem een uur niet gebruikt hebt. Na 5 foute pogingen moet je steeds langer wachten. Code vergeten? Dan log je opnieuw in met je
  NAS-account.
- Zoeken in alles (of in één map): titels, artiesten, albums, series, mappen en documenten, ook met een
  tikfout of zonder accenten.
- Onderaan Muziek, Film, Foto's en Bestanden, met een schakelaar tussen je eigen map en de gezamenlijke. Tablet: een
  vast paneel links met de mappenboom.
- Muziek en film ook als bak met cd's of videobanden, om doorheen te vegen. Een letterknop springt of zoekt.
- Een cd-speler die meekleurt met het album, en documenten lezen in de app zelf.
- Afspelen op een tv met Chromecast (door de eigenaar op een echte Chromecast geprobeerd), of nog mooier met
  de app Nasi TV op de tv zelf (zie hieronder).
- Muziek op Sonos: speakers en groepen op dezelfde wifi staan in dezelfde keuzelijst. Alleen muziek; nummers in
  een bestandstype dat Sonos niet kent (bijvoorbeeld Opus) worden overgeslagen.
- De app deelt alles in op wat het is, niet op de map waar het staat. De schakelaar tussen je eigen map en de
  gezamenlijke geldt overal, ook bij zoeken, en verandert alleen als je hem zelf omzet.
- Foto's als in een gewone fotobibliotheek: foto's en je eigen video's samen, als tijdlijn per maand, als albums
  of alleen de video's. De miniaturen worden op de achtergrond klaargezet.
- Bestanden: al het overige, in groepen zoals boeken, documenten, pdf's, presentaties en tabellen, elk met een
  eigen zoekveld. De gewone mappen staan achter een knop.
- Muziek op artiest, album en nummer; Film toont alleen films en series, met posters (series per seizoen, met
  volgende aflevering). Wat een film is en wat een eigen video, leidt de app af uit de namen; klopt het niet, dan
  houd je hem ingedrukt en zeg je het zelf. Lange lijsten hebben kopjes en een schuifbalk met letter of maand.
- Titels, series en albums komen uit mappen en bestandsnamen; muziekinfo uit de bestanden vult dat later
  rustig aan (uit te zetten). Er wordt niets op internet opgezocht.
- Foto's bekijken en inzoomen, video's verder kijken waar je was, muziek die doorspeelt met het scherm uit.
- Andere bestanden openen in een andere app.
- Uploaden (ook veel tegelijk), nieuwe map maken en downloaden naar Downloads/Nasi.
- Fotoback-up van de telefoon naar je eigen map: staat uit tot je hem aanzet, een keer per avond en alleen via
  wifi. Heb je een foto van de telefoon gewist, dan vraagt de app of hij op de NAS mag blijven. Pas na jouw keuze
  gaat hij naar een prullenbak op de NAS, en na 30 dagen wordt hij daar gewist.
  Wat mag blijven onthoudt de app: daar vraagt hij niet nog eens naar, ook niet als de foto later onder een
  andere naam op de telefoon terugkomt (de inhoud wordt dan vergeleken).
- Verder kan de app niets verwijderen of hernoemen. Een bestaand bestand wordt nooit overschreven.
- Geen maximum aan het aantal bestanden. De lijst en kleine miniaturen blijven op het apparaat bewaard; de
  originelen op de NAS veranderen niet.

## Nasi TV

Een kleine app voor een Android TV of Chromecast met Google TV. De telefoon vindt de tv zelf en toont hem in
de keuzelijst als "Nasi op <naam>": muziek met een draaiende cd, video en foto's schermvullend. Een tv zonder
Nasi TV werkt gewoon met casten zoals altijd.

Installeren met adb (zet eerst op de tv de ontwikkelaarsopties en foutopsporing via het netwerk aan):

    adb connect <tv-adres>
    adb -s <tv-adres> install -r Nasi-TV-x.y.z.apk
    adb -s <tv-adres> shell appops set nl.nasi.tv SYSTEM_ALERT_WINDOW allow

Met die laatste regel mag Nasi TV zichzelf openen als je op de telefoon iets start. Open de app daarna één
keer op de tv; na een herstart staat hij vanzelf weer klaar.

Koppelen (eenmalig): zet telefoon en tv op dezelfde wifi, kies de tv in de keuzelijst en typ de zes cijfers
die op de tv verschijnen. Daarna is de verbinding versleuteld en alleen voor gekoppelde telefoons. Vergeten
kan in Instellingen op de telefoon. Koppel thuis, op een netwerk dat je vertrouwt.

Zelf bouwen: `./gradlew :tv:assembleRelease`.

## Windows

Dezelfde schermen als op de telefoon, in een venster: muziek met de cd-speler en een wachtrij die naadloos
doorspeelt, video's met eigen bediening (spatie, pijltjes, F voor volledig scherm, Esc), ondertiteling en
geluidssporen, "Verder kijken" en volgende aflevering, miniaturen van video's en hoezen, uploaden met een
knop of door bestanden op een map te slepen, en de mediatoetsen van het toetsenbord. Casten, de fotoback-up
en meldingen zijn er niet. Documenten openen in het programma van Windows; programma's en scripts van de NAS
start Nasi nooit.

### Installeren

1. Download `Nasi-Windows-x.y.z.exe` van de releases op GitHub.
2. Start het bestand. Er is geen beheerder nodig: Nasi komt in je eigen account te staan, met een snelkoppeling
   in Start en desgewenst op het bureaublad.

Windows SmartScreen waarschuwt waarschijnlijk met "Uw pc is beschermd". Dat komt doordat het bestand niet met
een betaald certificaat ondertekend is; Windows kent de maker dus niet. Het zegt niets over wat erin zit, maar
het betekent ook dat Windows niets voor je controleert: download alleen van deze releases en vergelijk zo nodig
de controlesom (`certutil -hashfile Nasi-Windows-x.y.z.exe SHA256`). Daarna kies je "Meer informatie" en
"Toch uitvoeren".

Verwijderen gaat via Instellingen > Apps in Windows. Je instellingen en het versleutelde wachtwoord staan in
`%LOCALAPPDATA%\Nasi` en blijven daar; kies eerst in Nasi "Uitloggen" als die ook weg moeten. Op de NAS
verandert niets.

### Zelf bouwen

    ./gradlew :desktop:fetchMpv          # eenmalig: haalt libmpv op en controleert de sha256
    ./gradlew :desktop:run               # een testversie: schrijft alleen naar de test-NAS
    ./gradlew :desktop:windowsInstaller -Pnasi.release=true

Het installatiebestand en de `.sha256` komen in `desktop/build/installer`. `fetchMpv` zet libmpv in
`../windows-onderdelen/mpv/uitgepakt`; een andere map kies je met `-Pnasi.mpv=<map>`. Zonder libmpv bouwt
de app ook, maar speelt hij zelf niets af (`windowsInstaller` weigert dan).

### libmpv en licenties

Afspelen doet [libmpv](https://mpv.io), de LGPL-bouw (`-Dgpl=false`) van
[zhongfly/mpv-winbuild](https://github.com/zhongfly/mpv-winbuild), vastgezet op uitgave
`2026-12-29-79b6025643`. Het is een los bestand dat je mag vervangen. De licentieteksten en bronverwijzingen
staan in `desktop/licenties`, in de geïnstalleerde app en onder Instellingen > Over Nasi. De koppeling met
libmpv is eigen code; er zit geen GPL-code in Nasi.

## Installeren op Android

1. Download `Nasi-x.y.z.apk` van de releases op GitHub.
2. Open het bestand op het apparaat en sta installeren uit deze bron toe.

## Eerste keer instellen

De instelhulp loopt door: welkom, NAS zoeken (of het adres typen), inloggen, mappen controleren,
meldingen, een pincode kiezen (alleen op Android) en klaar.
Buitenshuis heb je een VPN naar het thuisnetwerk nodig (bijvoorbeeld Tailscale).
Zet de SMB-poort nooit open naar internet.

## Updates

De app kijkt hooguit eens per dag of er een nieuwe uitgave op GitHub staat (uit te zetten bij
Instellingen) en kan ook op verzoek zoeken. Er wordt niets over jou meegestuurd. Een download wordt
alleen geïnstalleerd als de controlesom klopt, het dezelfde app is, de versie nieuwer is en de
ondertekening gelijk is aan die van de geïnstalleerde app. Android kan om een bevestiging vragen.

### Een uitgave maken

1. Verhoog `versionCode` en `versionName` in `app/build.gradle.kts`, en `appVersion` in
   `desktop/build.gradle.kts`.
2. `./gradlew assembleRelease` (met een eigen sleutel, zie hieronder).
3. Maak een release met tag `v1.2.3` en voeg `Nasi-1.2.3.apk` en `Nasi-1.2.3.apk.sha256` toe
   (`sha256sum Nasi-1.2.3.apk > Nasi-1.2.3.apk.sha256`).
4. Voor Windows komen daar `Nasi-Windows-1.2.3.exe` en `Nasi-Windows-1.2.3.exe.sha256` bij (uit
   `desktop/build/installer`).

Zet de APK altijd in elke uitgave: de telefoon kijkt alleen naar de laatste. Een uitgave zonder
Windows-bestanden wordt op Windows niet aangeboden.

Gebruik altijd dezelfde sleutel; met een andere sleutel weigert de app de update.

## Bouwen

Nodig: JDK 21 en de Android SDK (platform 36).

    ./gradlew :link:test :tv:testDebugUnitTest :app:testDebugUnitTest :shared:testDebugUnitTest :shared:desktopTest :desktop:test lintDebug assembleDebug assembleRelease

De code: `shared` (schermen en toegang tot de NAS, voor allebei), `app` (Android), `desktop` (Windows),
`tv` en `link`.

Ondertekenen: zet `keystore.properties` in de hoofdmap van het project (staat in `.gitignore`) met
`storeFile`, `storePassword`, `keyAlias` en `keyPassword`. Bewaar de sleutel zelf buiten het project
en maak er een reservekopie van. Zonder dit bestand is de release-APK niet ondertekend.

## Test-NAS

Alleen voor ontwikkelen, met nepbestanden en openbare testwachtwoorden:

    cd test-nas
    docker compose up -d --build

Gebruikers `persoon1` (mag in de gezamenlijke testmap schrijven) en `persoon2`, wachtwoord
`test-<gebruiker>`. Gedeelde mappen: `personal_folder` en `testshare`. De server luistert alleen op
de eigen computer, poort 1445; in de emulator is het adres `10.0.2.2:1445`.

Zonder deze server worden de integratietests overgeslagen.

Updates testen kan met een eigen nepserver in een debugversie:
`./gradlew assembleDebug -Pnasi.updateApi=http://10.0.2.2:8765`.

## Privacy en veiligheid

- Het wachtwoord staat versleuteld op het apparaat (Android Keystore) en gaat niet mee in back-ups.
- Alleen SMB 2/3, ondertekend en waar mogelijk versleuteld; nooit als gast.
- Geen statistieken of crashrapporten, en de uitgaveversie schrijft niets in logcat.

## Bekende beperkingen

- Op Android hangt van het apparaat af welke formaten spelen (bijvoorbeeld sommige AVI- of HEVC-video's).
- Op Android worden losse ondertitelbestanden niet geladen; sporen in het videobestand zelf wel.
- Het overzicht zoekt tot 10 mappen diep, 5000 mappen, 30.000 foto's, video's en nummers en 10.000 andere
  bestanden. Het leest alleen mapinhoud; de mappen zelf werken altijd direct, ook buiten het overzicht.
- Bij een volgende ronde worden mappen zonder submappen overgeslagen als hun datum gelijk is. Een bestand
  dat onder dezelfde naam vervangen wordt, ziet het overzicht pas als de map geopend wordt of via
  "Opnieuw zoeken naar bestanden".
- Valt de verbinding precies tijdens een upload weg, dan kan een verborgen `.nasi-*.part` achterblijven.
- Grote uploads lopen via WorkManager; Android beperkt hoe lang dat in de achtergrond mag.
