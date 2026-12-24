# Notatki z terenu

Dwa błędy bez komunikatu, bez ostrzeżenia i bez śladu w logach. Zapisane tutaj, żeby następna osoba, która na nie trafi, nie straciła wieczoru.

[🇬🇧 English](field-notes.md) · [Powrót do README](../README.pl.md)

## Błąd, który pokocha tylko ekran główny

Na początku nowy widżet budował się poprawnie, przy każdym odświeżeniu wysyłał prawidłowe `RemoteViews`, a na telefonie i tak pokazywał płaskie **„Nie można wczytać widżetu”**. Nigdzie nie było wyjątku, w żadnym z dwóch procesów.

Okazało się, że ten ekran główny (HyperOS) po cichu odmawia wczytania układu `RemoteViews`, który odwołuje się do własnego stylu `style="@style/…"`. Style systemowe i zwykłe atrybuty wpisane w elemencie działają; nie działają tylko style zdefiniowane przez *aplikację* i nic nie zapisuje dlaczego. Minimalny układ testowy, dzielony na pół raz za razem, wskazał tę jedną linię. Od kiedy każdy atrybut jest wpisany wprost we wszystkich układach widżetu, wyświetla się bez zarzutu.

## Widżet nie dostanie Twojej czcionki

Aplikacja używa JetBrains Mono i Chakra Petch. Widżet **nie** i nie może.

Oba kroje były dołączone jako zwykłe zasoby Androida (`res/font/*.ttf`, sprawdzone w zbudowanym APK), a każdy `TextView` widżetu miał `android:fontFamily="@font/jetbrains_mono_extrabold"`. Skompilowało się to poprawnie, co potwierdza `aapt2 dump xmltree`. Na telefonie tekst był w Roboto. Bez ostrzeżenia, bez wyjątku, bez śladu w `logcat`.

Nic nie zmieniło:

- pełne ponowne wczytanie: ubicie ekranu głównego, a nie samo `updateAppWidget`. Atrybuty XML działają tylko przy wczytaniu układu, a aktualizacja jedynie *nakłada* wartości na istniejące widoki;
- wskazanie wprost pliku `.ttf` zamiast XML-a z `<font-family>`.

Rozstrzygnął test, w którym jeden podpis dostał `android:fontFamily="serif"`, a tytuł `"monospace"`: **oba zadziałały natychmiast.** Atrybut więc działa. To ekran główny nie wczytuje zasobów z czcionkami innej *aplikacji*, bo układ powstaje w jego własnym procesie. Ta sama rodzina cichych błędów co notatka o `style="@style/…"` wyżej.

Jedyne prawdziwe obejście to narysowanie każdego tekstu na bitmapie i wysłanie go przez `setImageViewBitmap`. Kłóci się to z obsługą kilku rozmiarów, bo każdy z nich niósłby własną kopię całego tekstu. Dlatego widżet zachowuje *zestawienie* krojów z aplikacji zamiast samych krojów: systemowy `monospace` dla wartości i `sans-serif-condensed` dla podpisów. Ta sama budowa i ten sam rytm, w takiej czcionce o stałej szerokości, jaką dołącza producent telefonu.
