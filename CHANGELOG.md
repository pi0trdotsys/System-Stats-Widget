# Changelog

The app shows the same descriptions before and after an update. Each new version is described in Polish first and then, under "English", in English. The app shows the part in its own language.

## 1.3.0 (2026-12-24)

- Aktualizacje z wnętrza aplikacji: System HUD znajduje nową wersję, wypisuje wszystkie zmiany i instaluje ją po Twoim potwierdzeniu.
- Sekcja „Aktualizacje” pod oknem: zainstalowana wersja, sprawdzanie na żądanie i historia zmian.
- Ping obok dzisiejszego pobierania, na widżecie i w aplikacji, a bez połączenia wyraźne `offline`.
- Wiersz z wersją Androida mówi, czy dostaje ona jeszcze poprawki bezpieczeństwa, a jeśli nie, to od kiedy.
- Nowy ekran startowy: celownik namierza, a radar omiata ekran. Na dole jest logo NullPointer Studio (Android 12 i nowsze).
- Znak studia na samym dole aplikacji.
- Zegar i ikony na pasku stanu są białe także wtedy, gdy telefon jest w jasnym trybie. Dotąd były czarne na czarnym.
- Okno zaczyna się pod zegarem i ikonami paska stanu, więc nie zasłaniają już jego górnej krawędzi.
- Zaktualizowane biblioteki, w tym poprawka bezpieczeństwa.
- Aplikacja raz na dobę sama sprawdza w tle, czy jest nowa wersja, i wysyła powiadomienie z listą zmian i przyciskiem „Zaktualizuj”. Przełącznik jest w sekcji „Aktualizacje”.
- Aplikacja i widżet mówią też po polsku. Język jest taki jak w telefonie, a w sekcji „Język” w aplikacji możesz wybrać inny.

### English

- Updates from inside the app: System HUD finds a new version, lists everything that changed and installs it once you confirm.
- An "Updates" section below the window: the installed version, a check on demand and the change history.
- Ping next to today's download, on the widget and in the app, and a clear `offline` without a connection.
- The Android line says whether your version still gets security updates, and since when it doesn't.
- A new splash screen: the sight locks on and the radar sweeps. The NullPointer Studio logo is at the bottom (Android 12 and newer).
- The studio mark at the very bottom of the app.
- The clock and icons in the status bar are white also when the phone is in light mode. They used to be black on black.
- The window starts below the clock and the status bar icons, so they no longer cover its top edge.
- Libraries updated, including a security fix.
- Once a day the app checks for a new version in the background and sends a notification with the changes and an "Update" button. The switch is in the "Updates" section.
- The app and the widget speak Polish too. They follow the language of the phone, and a "Language" section in the app lets you choose another one.

## 1.2.0 (2026-09-21)

- The widget is a terminal window now: rounded panel, three traffic lights, `device_info.sh` in the title bar and the refresh button on the right. Below it: a prompt line with the last refresh time, then `os` / `dev` / `soc`, then the tiles.
- CPU usage, GPU usage and battery health tiles are gone: an app without root cannot read them, so they had always shown made-up values. Real device details took their place: Android version, marketing name of the phone and the chip.
- Every tile is laid out as label, value, meter and sub-line, with much larger numbers. Meters are ten separate cells that change colour with severity.
- Four widget sizes instead of two, down to a strip one cell tall. On Android 12+ resizing switches the layout instantly.
- Battery level has its own tile.
- Runtime shows `--:--` instead of a misleading `00:00` when it cannot be estimated.
- Voltage rests green instead of amber, because amber means a warning everywhere else.
- Trend charts in the app drop the simulated values as soon as the first real reading arrives.
- Fonts are bundled with the app instead of being downloaded from Google Fonts. The widget uses the system's monospace and condensed fonts, because the launcher does not load fonts from other apps.
- The version number is now correct, so Android can tell the versions apart.
- Signed with a different key than 1.0.0 and 1.1.0: those versions have to be uninstalled first.

## 1.1.0 (2026-09-06)

- RAM, storage, battery temperature, battery level, uptime and today's data use turn amber and then red as limits are crossed, the same way on the widget and in the app.
- The app screen matches the widget: the same labels, daily download/upload totals instead of the current speed, and the real storage size.
- The "Remaining" tile no longer says `DISCHARGING` while the phone is charging.
- RAM and storage tiles show the real total capacity of the phone.
- JetBrains Mono is bundled with the Android app.

## 1.0.0 (2026-09-04)

- First Android app with a native, resizable home-screen widget: RAM, storage, download and upload today, remaining battery time, voltage, charge, temperature and uptime.
- Readings come from Android itself, with no simulated data on the phone.
- Tiles turn amber and then red as limits are crossed, for example after three days without a restart.
- Download and upload are counted from local midnight and survive a restart.
- Two layouts: a compact 2×2 view and the full grid.
- App icon based on the existing reticle logo.
