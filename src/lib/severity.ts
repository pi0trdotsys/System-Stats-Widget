// Mirrors android/.../widget/SystemStatsWidgetProvider.kt's severity thresholds
// and meter scales exactly, so the in-app HUD and the home-screen widget agree
// on when a tile is flagged and on how full its meter reads. "ok" keeps each
// metric's own accent colour — only "warn"/"crit" visibly change it, so the
// dashboard stays calm unless something actually needs attention.
export type Severity = "ok" | "warn" | "crit";

const GB = 1024 * 1024 * 1024;
const MB = 1024 * 1024;

/** Text-safe accent variants; see the note in styles.css on why these differ. */
export const AMBER_TEXT = "var(--hud-amber-text)";
export const RED_TEXT = "var(--hud-red-text)";

/** Saturated fills, used for meters and bars rather than for small text. */
export const AMBER_FILL = "var(--hud-amber)";
export const RED_FILL = "var(--hud-red)";

/**
 * Ceilings the meters fill against. Each one matches its metric's crit
 * threshold, so "meter full" and "tile red" happen together.
 */
export const DOWN_BUDGET_BYTES = 3 * GB;
export const UP_BUDGET_BYTES = 1 * GB;
export const UPTIME_BUDGET_SEC = 7 * 86400;

/** Li-ion operating window, used to scale the voltage meter. */
export const VOLT_MIN = 3.2;
export const VOLT_MAX = 4.45;

/** Colour for a value's text/unit at this severity. */
export function severityColor(severity: Severity, okColor: string): string {
  if (severity === "crit") return RED_TEXT;
  if (severity === "warn") return AMBER_TEXT;
  return okColor;
}

/** Colour for a meter's lit cells at this severity. */
export function fillColor(severity: Severity, okFill: string): string {
  if (severity === "crit") return RED_FILL;
  if (severity === "warn") return AMBER_FILL;
  return okFill;
}

export function severityForPercent(percent: number, warnAt: number, critAt: number): Severity {
  if (percent >= critAt) return "crit";
  if (percent >= warnAt) return "warn";
  return "ok";
}

export function severityForBytesToday(
  bytes: number,
  warnAtBytes: number,
  critAtBytes: number,
): Severity {
  if (bytes >= critAtBytes) return "crit";
  if (bytes >= warnAtBytes) return "warn";
  return "ok";
}

export function severityForUptime(uptimeSec: number): Severity {
  if (uptimeSec >= 7 * 86400) return "crit"; // hasn't restarted in a week+
  if (uptimeSec >= 3 * 86400) return "warn"; // hasn't restarted in 3+ days
  return "ok";
}

export function severityForBatteryLevel(batteryPercent: number, isCharging: boolean): Severity {
  if (isCharging) return "ok";
  if (batteryPercent <= 15) return "crit";
  if (batteryPercent <= 30) return "warn";
  return "ok";
}

/**
 * A missing sensor reads as "ok" rather than as a problem — the OEM not wiring
 * up a thermistor isn't a thermal event.
 */
export function severityForTemp(tempC: number | null): Severity {
  if (tempC === null) return "ok";
  if (tempC > 65) return "crit";
  if (tempC > 45) return "warn";
  return "ok";
}

export function severityForVoltage(voltage: number | null): Severity {
  if (voltage === null) return "ok";
  if (voltage < 3.5) return "crit";
  if (voltage < 3.8) return "warn";
  return "ok";
}

/** Same auto MB/GB formatting as the widget's formatBytes(). */
export function formatBytes(bytes: number): { value: string; unit: "MB" | "GB" } {
  if (bytes >= GB) return { value: (bytes / GB).toFixed(2), unit: "GB" };
  return { value: (bytes / MB).toFixed(0), unit: "MB" };
}
