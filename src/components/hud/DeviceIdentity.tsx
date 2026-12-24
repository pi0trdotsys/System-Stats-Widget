import type { DeviceInfo, OnlineStatus } from "@/hooks/useSystemStats";
import { useLanguage } from "@/lib/i18n";

type Props = {
  device: DeviceInfo;
  /** Adds whether this Android version is still supported, once that's known. */
  online?: OnlineStatus | null;
  /** Last-refresh clock, right-aligned on the prompt line. */
  syncedAt?: string;
};

function Row({ label, value, warn }: { label: string; value: string; warn?: boolean }) {
  return (
    <div className="flex items-baseline gap-2">
      <span className="w-8 shrink-0 font-display text-[10px] font-semibold uppercase tracking-[0.05em] text-[var(--hud-text-700)]">
        {label}
      </span>
      <span
        className={`truncate font-mono text-[11px] font-medium ${warn ? "text-[var(--hud-amber-text)]" : "text-[var(--hud-text-300)]"}`}
      >
        {value}
      </span>
    </div>
  );
}

/**
 * The `device_info.sh` output block: what this phone is, printed as if the
 * script in the title bar had just run.
 *
 * This replaced the CPU%, GPU% and battery-health% tiles. Those could never
 * show a real reading on an unrooted device — Android exposes no public
 * system-wide CPU-load or GPU-usage API, and BatteryManager reports a coarse
 * GOOD/OVERHEAT/DEAD status rather than a wear percentage — so they were
 * hardcoded 0/0/100. Identity is something the platform reports truthfully.
 *
 * It sits directly on the window background with no card around it, which is
 * what makes it read as terminal output rather than as three more tiles.
 */
export function DeviceIdentity({ device, online, syncedAt }: Props) {
  const { t, decimal } = useLanguage();
  // The two names that stand for "no name"; every other one comes from the phone.
  const names: Record<string, string> = {
    "unknown device": t("deviceUnknown"),
    "web preview": t("webPreview"),
  };
  const soc = [device.socLabel ?? t("socUnknown"), `${device.cpuCores}C`]
    .concat(device.cpuMaxMhz ? [`${decimal((device.cpuMaxMhz / 1000).toFixed(1))}GHz`] : [])
    .join(" · ");

  return (
    <div className="flex flex-col gap-[3px]">
      <div className="flex items-baseline justify-between gap-2">
        <span className="font-mono text-[11px] font-medium text-[var(--hud-green-text)]">
          $ ./device_info.sh
        </span>
        {syncedAt ? (
          <span className="shrink-0 font-mono text-[11px] font-medium text-[var(--hud-text-700)]">
            {syncedAt}
          </span>
        ) : null}
      </div>

      <Row
        label="os"
        value={online?.os ?? `${device.osLabel} · API ${device.apiLevel}`}
        warn={online?.supported === false}
      />
      <Row label="dev" value={names[device.deviceName] ?? device.deviceName} />
      <Row label="soc" value={soc} />
    </div>
  );
}
