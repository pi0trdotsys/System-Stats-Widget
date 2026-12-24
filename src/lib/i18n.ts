// Polish and English. The app follows the phone (Polish on a Polish phone, English on any other) unless the user
// chooses a language. In the Android app the choice is kept by the native side (AppLanguage.kt), because the widget
// and the notifications need it too; in a browser it is kept in localStorage.
import { useSyncExternalStore } from "react";
import { Capacitor } from "@capacitor/core";
import { SystemStatsNative } from "./native";

const en = {
  live: "live",
  ram: "RAM",
  storage: "Storage",
  temp: "Temp",
  battery: "Battery",
  runtime: "Runtime",
  voltage: "Voltage",
  down: "Down",
  up: "Up",
  uptime: "Uptime",
  tempSub: "battery",
  noCharge: "charge n/a",
  noCurrent: "current n/a",
  charging: "Charging",
  discharging: "Discharging",
  noRuntime: "n/a charging",
  remaining: "remaining",
  todayDown: "today rx",
  todayUp: "today tx",
  rebootNow: "reboot now",
  rebootSoon: "reboot soon",
  socUnknown: "soc unknown",
  deviceUnknown: "unknown device",
  webPreview: "web preview",
  ramTrend: "RAM trend",
  tempTrend: "Temp trend",
  collecting: "collecting…",
  ramMeter: "RAM used",
  storageMeter: "Storage used",
  tempMeter: "Battery temperature",
  batteryMeter: "Battery level",
  voltageMeter: "Cell voltage",
  downMeter: "Data received today",
  upMeter: "Data sent today",
  uptimeMeter: "Time since restart",
  about:
    "Every value is a real Android reading. CPU load, GPU load and battery wear are absent because the platform doesn't expose them to an unrooted app. Ping is the time it takes to open a connection to Cloudflare; Android support comes from endoflife.date.",
  language: "Language",
  languageSystem: "Same as phone",
  notFound: "Page not found",
  notFoundText: "The page you're looking for doesn't exist or has been moved.",
  goHome: "Go home",
  failed: "This page didn't load",
  failedText: "Something went wrong on our end. You can try refreshing or head back home.",
  tryAgain: "Try again",
};

export type TextKey = keyof typeof en;

const pl: Record<TextKey, string> = {
  live: "na żywo",
  ram: "RAM",
  storage: "Pamięć",
  temp: "Temp",
  battery: "Bateria",
  runtime: "Zostało",
  voltage: "Napięcie",
  down: "Pobrane",
  up: "Wysłane",
  uptime: "Działa",
  tempSub: "bateria",
  noCharge: "mAh: brak",
  noCurrent: "prąd: brak",
  charging: "Ładowanie",
  discharging: "Na baterii",
  noRuntime: "nie dotyczy",
  remaining: "do zera",
  todayDown: "dziś rx",
  todayUp: "dziś tx",
  rebootNow: "zrestartuj",
  rebootSoon: "restart?",
  socUnknown: "soc nieznany",
  deviceUnknown: "nieznane urządzenie",
  webPreview: "podgląd w przeglądarce",
  ramTrend: "Wykres RAM",
  tempTrend: "Wykres temp",
  collecting: "zbieram…",
  ramMeter: "Zajęty RAM",
  storageMeter: "Zajęta pamięć na dane",
  tempMeter: "Temperatura baterii",
  batteryMeter: "Poziom baterii",
  voltageMeter: "Napięcie ogniwa",
  downMeter: "Dane pobrane dzisiaj",
  upMeter: "Dane wysłane dzisiaj",
  uptimeMeter: "Czas od uruchomienia telefonu",
  about:
    "Każda wartość to prawdziwy odczyt z Androida. Nie ma tu obciążenia procesora i grafiki ani zużycia baterii, bo system nie udostępnia ich aplikacji bez roota. Ping to czas otwarcia połączenia z Cloudflare, a dane o wsparciu Androida pochodzą z endoflife.date.",
  language: "Język",
  languageSystem: "Jak w telefonie",
  notFound: "Nie ma takiej strony",
  notFoundText: "Strona, której szukasz, nie istnieje albo została przeniesiona.",
  goHome: "Strona główna",
  failed: "Strona się nie wczytała",
  failedText: "Coś poszło nie tak po naszej stronie. Odśwież stronę albo wróć na główną.",
  tryAgain: "Spróbuj ponownie",
};

export const texts = { en, pl };

export type LanguageChoice = "system" | "pl" | "en";

interface Language {
  choice: LanguageChoice;
  polish: boolean;
}

export interface LanguagePlugin {
  getLanguage(): Promise<Language>;
  setLanguage(options: { choice: LanguageChoice }): Promise<Language>;
}

const KEY = "system-hud-language";

/** Polish for a Polish phone or a Polish choice, English for everything else. */
export function isPolish(choice: LanguageChoice, phone: string): boolean {
  return choice === "system" ? phone.toLowerCase().split("-")[0] === "pl" : choice === "pl";
}

/** The server doesn't know the phone, so its page is in English until the browser takes over. */
const onServer: Language = { choice: "system", polish: false };

let current: Language | null = null;
const listeners = new Set<() => void>();

function saved(): LanguageChoice {
  try {
    const value = localStorage.getItem(KEY);
    return value === "pl" || value === "en" ? value : "system";
  } catch {
    return "system"; // storage switched off in the browser
  }
}

function read(): Language {
  if (!current) {
    const choice = saved();
    current = { choice, polish: isPolish(choice, navigator.language) };
  }
  return current;
}

function apply(next: Language) {
  try {
    localStorage.setItem(KEY, next.choice);
  } catch {
    // The choice then lasts until the page is closed.
  }
  if (current?.choice === next.choice && current.polish === next.polish) return;
  current = next;
  listeners.forEach((listener) => listener());
}

/** The language can also be changed in the phone's settings, so it is read again on every return to the app. */
function askNative() {
  if (document.hidden) return;
  SystemStatsNative.getLanguage()
    .then(({ choice, polish }) => apply({ choice, polish }))
    .catch(() => {
      // Plugin missing: the language of the WebView stays.
    });
}

function subscribe(listener: () => void) {
  if (listeners.size === 0 && Capacitor.isNativePlatform()) {
    askNative();
    document.addEventListener("visibilitychange", askNative);
  }
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
    if (listeners.size === 0) document.removeEventListener("visibilitychange", askNative);
  };
}

export function chooseLanguage(choice: LanguageChoice) {
  if (Capacitor.isNativePlatform()) {
    void SystemStatsNative.setLanguage({ choice }).then(({ polish }) => apply({ choice, polish }));
  } else {
    apply({ choice, polish: isPolish(choice, navigator.language) });
  }
}

export function useLanguage() {
  const { choice, polish } = useSyncExternalStore(subscribe, read, () => onServer);
  return {
    choice,
    polish,
    t: (key: TextKey) => texts[polish ? "pl" : "en"][key],
    /** 31.4 is 31,4 in Polish. */
    decimal: (value: string) => (polish ? value.replace(".", ",") : value),
  };
}
