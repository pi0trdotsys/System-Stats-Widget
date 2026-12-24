<div align="center">

<img src="android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="">

# System HUD

**Parametry Twojego telefonu w małym oknie terminala: aplikacja na Androida, widżet i strona w przeglądarce.**

[🇬🇧 English](README.md) · 🇵🇱 Polski

[![CI](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml)
[![Wydanie](https://img.shields.io/github/v/release/pi0trdotsys/System-Stats-Widget)](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest)
![Android 7+](https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white)
[![Licencja](https://img.shields.io/github/license/pi0trdotsys/System-Stats-Widget)](LICENSE)

[**Pobierz**](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest) · [Lista zmian](CHANGELOG.md) · [Zgłoś problem](https://github.com/pi0trdotsys/System-Stats-Widget/issues)

</div>

Większość monitorów systemu pokazuje liczbę. Ten pokazuje **nastrój**. System HUD rysuje pamięć, miejsce na dane, sieć, baterię, temperaturę i czas pracy jako małe okno terminala z macOS, z `device_info.sh` na pasku tytułu. Siedzi cicho, czarno-zielony, dopóki coś nie wyjdzie poza normę. Wtedy dany kafelek robi się bursztynowy, potem czerwony, i mówi dlaczego. Bez powiadomień i bez marudzenia, po prostu widżet, który czasem unosi brew.

## Zrzuty ekranu

| Widżet | Aplikacja |
| --- | --- |
| <img src="docs/screenshots/en/android-widget.png" width="330" alt="Widżet na ekranie głównym: okno terminala z wersją Androida, modelem telefonu, układem i dziewięcioma kafelkami; dzisiejsze pobieranie jest bursztynowe"> | <img src="docs/screenshots/pl/in-app-hud.png" width="330" alt="Aplikacja: to samo okno z dwoma wykresami pod kafelkami"> |

Liczby na zrzutach są przykładowe. Na Twoim telefonie są prawdziwe, a [tabela uczciwości](#tabela-uczciwości) mówi, skąd pochodzi każda z nich.

## Funkcje

- **Dziewięć kafelków na żywo**: RAM, miejsce na dane, temperatura baterii, jej poziom, pozostały czas, napięcie, pobieranie, wysyłanie i czas pracy. Aplikacja dodaje dwa wykresy.
- **Czym ten telefon właściwie jest**: wersja Androida, model i układ, tuż pod paskiem tytułu.
- **Kolor tylko wtedy, gdy zasłużony**: kafelek robi się bursztynowy, a potem czerwony, przy tych samych progach w aplikacji i na widżecie.
- **Cztery rozmiary widżetu**: od pełnego okna po pasek wysoki na jedno pole. Rozmiar zmieniasz przeciągnięciem.
- **Dzisiejszy ruch w sieci**: pobieranie i wysyłanie liczone od północy. Restart nie kasuje licznika.
- **Ping obok pobierania**: i zwykłe `brak sieci`, gdy nie ma połączenia.
- **Aktualizacje bezpieczeństwa**: linia z Androidem mówi, czy Twoja wersja nadal je dostaje, a jeśli nie, to od kiedy.
- **Tylko prawdziwe odczyty**: nie ma kafelka dla niczego, czego aplikacja nie zmierzy bez roota.
- **Po polsku i po angielsku**: aplikacja i widżet mówią językiem telefonu albo tym, który wybierzesz w aplikacji.
- **Aktualizacje z wnętrza aplikacji**: aplikacja znajduje nową wersję, wypisuje wszystkie zmiany i instaluje ją po Twoim potwierdzeniu.

## Jak zacząć

### Instalacja

1. Na telefonie z Androidem 7.0 lub nowszym pobierz plik `.apk` z [najnowszego wydania](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest).
2. Otwórz go i zezwól na instalację z tego źródła, gdy Android o to zapyta.
3. Przytrzymaj ekran główny, wybierz **Widżety**, potem **System HUD** i przeciągnij do dowolnego rozmiaru.

### Aktualizacja

Od wersji 1.3.0 aplikacja sama bierze nowe wersje z [wydań](https://github.com/pi0trdotsys/System-Stats-Widget/releases) tego repozytorium. Sprawdza je po otwarciu, najwyżej co 6 godzin. Raz na dobę sprawdza też w tle, także gdy nikt jej nie otwiera, i wysyła jedno powiadomienie na wersję: z listą zmian i przyciskiem **Zaktualizuj**. Powiadomienia wyłączysz przełącznikiem w sekcji **Aktualizacje**. Przed instalacją upewnia się, że plik jest dokładnie tym, który tu opublikowano, jest nowszy i ma podpis tym samym kluczem. Możesz też sprawdzić ręcznie i przeczytać historię zmian w sekcji **Aktualizacje** na dole aplikacji.

Starsze wersje jeszcze tego nie potrafią: następną pobierz ręcznie ze strony wydań. Wersje 1.0.0 i 1.1.0 były podpisane innym kluczem i trzeba je najpierw odinstalować.

### Budowanie ze źródeł

```bash
bun install
bun run dev                 # wersja web w przeglądarce

bun run build:capacitor     # statyczna paczka na telefon, w capacitor-www/
bunx cap sync android       # kopiuje ją do projektu Androida
cd android
./gradlew assembleDebug     # APK w app/build/outputs/apk/debug/
```

Android wymaga **JDK 21 lub nowszego** i Android SDK z `platforms;android-36` oraz `build-tools;36.0.0`. Ścieżkę do SDK wpisz w `android/local.properties`, **zwykłymi ukośnikami**. W tym pliku `\` to znak specjalny, więc `C:\Users\…` po cichu zamienia się w `C:Users…`:

```properties
sdk.dir=C:/Android/sdk
```

Telefony Xiaomi z HyperOS blokują `adb install`, dopóki nie włączysz **Opcje programisty → Instaluj przez USB**. Android nie zaktualizuje też aplikacji podpisanej innym kluczem: jeśli zainstalowany build pochodzi z innego komputera, najpierw użyj `adb uninstall`.

## Rozmiary widżetu

| Rozmiar | Co dostajesz |
| --- | --- |
| 4×5 i większy | całe okno: linia poleceń, trzy linie o telefonie i wszystkie dziewięć kafelków |
| około 4×3 do 4×4 | trzy linie o telefonie i sześć kafelków |
| około 2×2 do 3×2 | jedna linia o telefonie i cztery najważniejsze kafelki |
| 1 pole wysokości (2×1 do 4×1) | bez okna, trzy duże liczby. Pasek tytułu zjadłby jedną trzecią wysokości |

Na Androidzie 12 i nowszych ekran główny dostaje wszystkie pasujące układy naraz, więc przełączają się w chwili zmiany rozmiaru.

## Pierścień nastroju

Każdy kafelek jest domyślnie spokojny. Żadnej tęczy ani niepokojących gradientów na liczbach, z którymi wszystko w porządku.

| Stan | Kiedy | Wygląd |
| --- | --- | --- |
| 🟢 w normie | wszystko w zakresie | biel i zieleń, spokojna ramka |
| 🟡 podwyższony | za miękkim progiem | bursztynowa liczba i ramka |
| 🔴 krytyczny | za twardym progiem | czerwona liczba i ramka |

<details>
<summary><b>Dokładne progi</b></summary>
<br>

| Kafelek | 🟡 bursztynowy | 🔴 czerwony |
| --- | --- | --- |
| RAM | 70% zajęte | 90% zajęte |
| Miejsce na dane | 80% zajęte | 95% zajęte |
| Temperatura baterii | 45°C | 65°C |
| Poziom baterii, gdy się nie ładuje | 30% lub mniej | 15% lub mniej |
| Czas pracy | 3 dni | 7 dni. No dalej, zrestartuj go |
| Pobieranie / wysyłanie dzisiaj | 1 GB / 200 MB | 3 GB / 1 GB |
| Napięcie | poniżej 3,8 V | poniżej 3,5 V |

Są zapisane w [`SystemStatsWidgetProvider.kt`](android/app/src/main/java/dev/pi0trdotsys/systemhud/widget/SystemStatsWidgetProvider.kt), a dla aplikacji powtórzone w [`severity.ts`](src/lib/severity.ts).

</details>

## Tabela uczciwości

Nie udajemy liczb, których nie da się odczytać. Android część z nich zamknął, a innych nigdy nie udostępnił, więc oto co jest prawdziwe i skąd pochodzi:

| Odczyt | Prawdziwy na Androidzie | Źródło |
| --- | --- | --- |
| Poziom, napięcie, temperatura, prąd i ładunek baterii | tak, na żywo | `BatteryManager`, publiczne API |
| RAM zajęty i cały | tak, na żywo | `ActivityManager.MemoryInfo` |
| Miejsce zajęte i całe | tak, na żywo | `StatFs` |
| Pobieranie i wysyłanie **dzisiaj** | tak, sumowane | zmiany `TrafficStats`, zapisywane od północy |
| Czas pracy | tak, na żywo | `SystemClock.elapsedRealtime()` |
| Ping | tak, mierzony | czas otwarcia pustego połączenia z Cloudflare |
| Wersja Androida, nazwa kodowa, API | tak | `Build.VERSION` i tabela nazw (`36 → Baklava`) |
| Wsparcie tej wersji Androida | tak, raz na dobę | lista z [endoflife.date](https://endoflife.date/android) |
| Nazwa telefonu | tak | `ro.product.marketname`, a gdy jej nie ma, producent i model |
| Układ | tak | `Build.SOC_MODEL` i tabela nazw (`SM8850 → Snapdragon 8 Elite Gen 5`), a gdy jej brak, sam numer części |
| Rdzenie i najwyższe taktowanie | tak, jeśli telefon pozwala | `availableProcessors()` i `/sys/.../cpufreq`; gdzie producent to blokuje, wartość jest pominięta, nigdy zmyślona |

**Trzy kafelki zostały usunięte, a nie naprawione.** Użycie CPU, użycie GPU i zdrowie baterii od początku pokazywały wpisane na stałe `0`, `0` i `100`, bo aplikacja bez roota nie może ich odczytać. Od Androida 8 aplikacje nie mają dostępu do obciążenia CPU całego systemu, publicznego API dla użycia GPU *nigdy* nie było, a `BatteryManager` zamiast procentu zużycia podaje tylko ogólne `GOOD`/`OVERHEAT`/`DEAD`. Kafelek, który może pokazać tylko jedną liczbę, to nie odczyt, tylko dekoracja.

W przeglądarce wszystkie wartości na żywo są udawane na potrzeby pokazu: losowo się wahają, a licznik ruchu powoli rośnie. Aplikacja na telefonie wyrzuca je, gdy tylko przyjdzie pierwszy prawdziwy odczyt, więc wykresy nigdy nie pokazują zmyślonej historii.

## Jak to działa

```mermaid
flowchart LR
    A[React + TanStack Start] -->|bun run build:capacitor| B[statyczna paczka]
    B -->|Capacitor| C[powłoka Androida]
    C --> D[SystemStatsPlugin]
    E[Kotlin: BatteryManager · StatFs · TrafficStats] --> D
    E --> F[widżet na ekranie głównym]
    D -->|te same dane, te same progi| A
```

- **Jedno źródło odczytów.** Mała wtyczka Capacitora daje aplikacji ten sam odczyt, którego używa widżet, więc zawsze się zgadzają, łącznie z tym, które kafelki świecą teraz na bursztynowo.
- **Aplikacja.** Odczytuje wszystko co sekundę, a ping mierzy co 10 sekund. Dane o telefonie czyta raz, bo nie mogą się zmienić, gdy aplikacja działa.
- **Widżet.** Klasyczne `RemoteViews`, odświeżane mniej więcej co 30 sekund przez `AlarmManager`, a co 15 minut dla pewności przez `WorkManager`. To tanie, bo każdy odczyt to lokalne wywołanie systemu; z sieci korzystają tylko ping i lista wsparcia. Liczniki ruchu są w `SharedPreferences`.
- **Mierniki.** Dziesięć osobnych komórek zamiast `ProgressBar`. `RemoteViews` nie potrafi zmienić koloru paska postępu, a tło komórki to jedno wywołanie, zresztą i tak lepiej się to czyta jako wskaźnik poziomu.
- **Kroje pisma.** JetBrains Mono dla wartości, więc liczba przeskakująca z `9` na `10` nie przesuwa sąsiadów, i Chakra Petch dla podpisów. Oba są w aplikacji, bo telefony często nie mają internetu.

Dwa błędy kosztowały po jednym wieczorze i są opisane, żebyś Ty mógł swój zachować: [notatki z terenu](docs/field-notes.pl.md).

## Wersja w przeglądarce

| Web | Android |
| --- | --- |
| aplikacja TanStack Start, którą postawisz gdziekolwiek | natywna aplikacja z Capacitorem w środku |
| animowany panel, zawsze włączony, świetny na drugi monitor | **prawdziwy** widżet na ekran główny, ze zmianą rozmiaru |
| udawane liczby | prawdziwy sprzęt, odczytany w Kotlinie |
| te same progi i kolory | w zasadzie wszystko to samo |

## Prywatność

Aplikacja łączy się z internetem tylko w trzech sprawach:

- **GitHub**: publiczna lista wydań i nowa wersja,
- **Cloudflare** (`1.1.1.1`): puste połączenie, które mierzy ping,
- **[endoflife.date](https://endoflife.date/android)**: raz na dobę lista wspieranych wersji Androida, porównywana na telefonie.

Żadne dane o telefonie nie są nigdzie wysyłane. Bez połączenia cała reszta działa jak wcześniej.

## Technologie

- Web: React 19, TanStack Start i Router, Tailwind CSS 4, TypeScript, Vite
- Android: Capacitor 8, Kotlin i Java, `RemoteViews`, WorkManager i AlarmManager
- Narzędzia: Bun, Gradle, JDK 21, Android SDK 36

## Dla deweloperów

`bun run lint` i `bun run test` sprawdzają część web, a `./gradlew testDebugUnitTest lintDebug` w `android/` część natywną.

`RemoteViews` nie obsługuje `<include>`, więc cztery układy widżetu to około 4000 linii prawie identycznego XML-a. Nie edytuj ich ręcznie: zmień opis kafelka w [`tools/gen-widget-layouts.sh`](tools/gen-widget-layouts.sh), uruchom skrypt i zapisz wynik w repozytorium.

## Status projektu

Aktywny. Na liście:

- [ ] prawdziwe obciążenie CPU całego systemu na telefonach z rootem
- [ ] tekst rysowany jako obraz, żeby widżet mógł używać krojów pisma aplikacji
- [ ] widżet na iOS (WidgetKit), z tymi samymi zasadami uczciwości
- [ ] FAQ „dlaczego mój kafelek GPU zawsze pokazuje 0”, którego nikt nie przeczyta. Teraz naprawdę bez odpowiedzi, bo kafelka już nie ma

<details>
<summary><b>Już zrobione</b></summary>
<br>

- [x] prawdziwa bateria, RAM, miejsce na dane i czas pracy
- [x] natywny widżet ze zmianą rozmiaru, zgodny z aplikacją
- [x] adaptacyjna ikona aplikacji
- [x] dzienne pobieranie i wysyłanie zamiast prędkości w jednej chwili
- [x] kolory według progów, wspólne dla aplikacji i widżetu
- [x] okno terminala, z `device_info.sh` i całą resztą
- [x] prawdziwa tożsamość telefonu zamiast trzech kafelków, które nigdy nie mogły być prawdziwe
- [x] cztery rozmiary, przekazywane ekranowi głównemu razem

</details>

## Licencja

MIT, zobacz [LICENSE](LICENSE).

Zbudowane z 🖤 i nieprzyzwoitym szacunkiem dla prawdziwych danych przez [@pi0trdotsys](https://github.com/pi0trdotsys).

`// sigma.forecast() > the dashboard waits for no one_`
