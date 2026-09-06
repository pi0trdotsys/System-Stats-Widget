// Mirrors android/.../widget/SystemStatsWidgetProvider.kt's severity thresholds
// exactly, so the in-app HUD and the home-screen widget agree on when a tile
// is flagged. "ok" keeps each metric's own accent color — only "warn"/"crit"
// visibly change it, so the dashboard stays calm unless something actually
// needs attention.
export type Severity = "ok" | "warn" | "crit";

export const AMBER = "#f59e0b";
export const RED = "#ef4444";

export function severityColor(severity: Severity, okColor: string): string {
  if (severity === "crit") return RED;
  if (severity === "warn") return AMBER;
  return okColor;
}

export function severityForPercent(percent: number, warnAt: number, critAt: number): Severity {
  if (percent >= critAt) return "crit";
  if (percent >= warnAt) return "warn";
  return "ok";
}

export function severityForBytesToday(bytes: number, warnAtBytes: number, critAtBytes: number): Severity {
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

export function severityForTemp(tempC: number): Severity {
  if (tempC > 65) return "crit";
  if (tempC > 45) return "warn";
  return "ok";
}

export function severityForVoltage(voltage: number): Severity {
  if (voltage < 3.5) return "crit";
  if (voltage < 3.8) return "warn";
  return "ok";
}

const GB = 1024 * 1024 * 1024;
const MB = 1024 * 1024;

/** Same auto MB/GB formatting as the widget's formatBytes(). */
export function formatBytes(bytes: number): { value: string; unit: "MB" | "GB" } {
  if (bytes >= GB) return { value: (bytes / GB).toFixed(2), unit: "GB" };
  return { value: (bytes / MB).toFixed(0), unit: "MB" };
}
