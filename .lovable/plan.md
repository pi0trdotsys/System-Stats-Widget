## Cel
Zbudować mobilną PWA-dashboard w kierunku **„Cyber-grid tactical"** — ciemne tło, karty z neonowymi akcentami (zielony/niebieski/bursztynowy), monospace typografia, scanline overlay. 12 kafelków hardware z symulowanymi live danymi. Instalowalna jako skrót na ekranie głównym telefonu.

## Struktura

- **Header**: nazwa node'a (`PX-990-MK4`), status dot pulsujący, `SYSTEM_STATUS: NOMINAL`.
- **Grid 3-kolumnowy × 4 rzędy = 12 kafelków** (jak w wybranym prototypie):
  1. CPU_Load — % + pasek + mini bar sparkline (zielony)
  2. RAM_Used — % + pasek + tekst `X / 16GB` (niebieski)
  3. Disk_Vol — % + pasek + `NVMe_01` (szary)
  4. GPU_Util — % + pasek + mini bary (zielony)
  5. Net_Down — MB/s + sparkline (niebieski)
  6. Net_Up — MB/s + sparkline (szary)
  7. Battery Remaining — `HH:MM` + `DISCHARGING` (bursztyn)
  8. Voltage — V + 3-segmentowy wskaźnik
  9. Capacity — mAh + `DESIGN: 5000`
  10. Health — % + odznaka `OPTIMAL` (zielony)
  11. Core_Temp — °C + pasek (bursztyn)
  12. Uptime — `Xd Yh` + `HH:MM:SS.ms` + PID
- **Footer**: `Hardware_Encryption: AES-256 ACTIVE` + `SYNC_STABLE`.
- Scanline overlay na całej stronie.

## Live dane (symulacja)
- Hook `useSystemStats` z `setInterval(1000)` — random-walk w realistycznych zakresach (CPU 5–85%, RAM 40–75%, sieć skoki, bateria powoli spada, napięcie ~3.7–4.1V, uptime rośnie liniowo).
- Bufor ostatnich ~20 próbek per metryka do sparkline'ów.
- Sparkline: mały inline SVG.

## PWA (skrót na ekranie głównym)
- `public/manifest.webmanifest`: name „System HUD", short_name „HUD", `display: standalone`, theme_color `#050505`, background_color `#050505`, ikony 192/512 (wygenerowane).
- Tagi `<link rel="manifest">`, `theme-color`, `apple-touch-icon` w `src/routes/__root.tsx`.
- **Bez** service workera / offline mode — tylko manifest + ikony (zgodnie z zasadą minimalnego zakresu PWA).
- Po instalacji: iOS „Dodaj do ekranu początkowego", Android „Zainstaluj aplikację" → ikona otwiera dashboard fullscreen bez paska przeglądarki.

## Design tokens (z prototypu → do `src/styles.css`)
- Bg: `#050505`, card: `#111112`, border: `white/5`
- Neon green `#22c55e`, neon blue `#3b82f6`, neon amber `#f59e0b`, neon red `#ef4444`
- Fonty przez `<link>` w `__root.tsx`: JetBrains Mono (400/700), Inter (400/600/800)

## Pliki
- `src/routes/index.tsx` — pełny dashboard (zastępuje placeholder), head() z tytułem „System HUD — Hardware Monitor" i opisem PL
- `src/routes/__root.tsx` — head links (fonty, manifest, theme-color, apple-touch-icon)
- `src/hooks/useSystemStats.ts` — symulator metryk + bufory sparkline'ów
- `src/components/hud/StatCard.tsx` — generyczna karta
- `src/components/hud/Sparkline.tsx` — inline SVG sparkline
- `src/components/hud/BarMeter.tsx` — pasek postępu z glow
- `src/styles.css` — dodane tokeny kolorów i klasa scanline overlay
- `public/manifest.webmanifest`
- `public/icon-192.png`, `public/icon-512.png` — wygenerowane (ciemne z neonowo-zielonym symbolem HUD)

## Responsywność
- Portret telefonu: grid 3×4 (jak prototyp).
- Desktop/tablet: ten sam layout wycentrowany, max-width ~480px — dashboard zaprojektowany pod telefon.

## Bez
- Backendu / Lovable Cloud
- Prawdziwych API systemowych (przeglądarka tego nie udostępnia — używamy symulacji)
- Service workera / offline
- Zegara i pogody
