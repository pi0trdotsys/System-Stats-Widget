import type { ReactNode } from "react";
import type { Severity } from "@/lib/severity";

type Props = {
  label: string;
  /** The headline number. */
  value: string;
  /** Unit suffix, baseline-aligned against the value. */
  unit?: string;
  /** Colour for the unit while severity is "ok" — the metric's own accent. */
  unitColor?: string;
  severity?: Severity;
  /**
   * Multiplier on the headline size, for the tiles whose value is text rather
   * than two or three digits ("2d 04h", "04:11"). Mirrors the per-tile scale in
   * the widget's layouts, so the same tile is the same size in both surfaces.
   */
  valueScale?: number;
  /** Meter or badge; sits directly above the sub-line. */
  meter?: ReactNode;
  /** Small caption under the meter. */
  sub?: string;
  subColor?: string;
};

/** Headline size at scale 1, in px. */
const VALUE_PX = 22;

const BORDER: Record<Severity, string> = {
  ok: "border-[var(--hud-card-border)]",
  warn: "border-[#f59e0b66]",
  crit: "border-[#ef444480]",
};

const VALUE: Record<Severity, string> = {
  ok: "text-[var(--hud-text-100)]",
  warn: "text-[var(--hud-amber-text)]",
  crit: "text-[var(--hud-red-text)]",
};

/**
 * One metric tile, laid out on the same four-slot rhythm as the widget's cards:
 * label at the top, value under it, then meter and sub-line pinned to the
 * bottom. Every tile fills all four slots, which is what keeps a grid of them
 * looking even — the previous version left some tiles with a trailing sparkline
 * and others with nothing, so the rows never lined up.
 */
export function StatCard({
  label,
  value,
  unit,
  unitColor = "var(--hud-text-500)",
  severity = "ok",
  valueScale = 1,
  meter,
  sub,
  subColor = "var(--hud-text-600)",
}: Props) {
  const accent =
    severity === "ok"
      ? unitColor
      : severity === "warn"
        ? "var(--hud-amber-text)"
        : "var(--hud-red-text)";

  return (
    <div
      className={`flex min-w-0 flex-col rounded-lg border bg-[var(--hud-card)] p-3 ${BORDER[severity]} transition-colors duration-500`}
    >
      <span className="truncate font-display text-[10px] font-semibold uppercase tracking-[0.07em] text-[var(--hud-text-500)]">
        {label}
      </span>

      <div className="mt-1 flex items-baseline gap-[2px]">
        {/* nowrap: a value that wraps to a second line pushes the meter and
            caption down and breaks the grid's shared rhythm. */}
        <span
          className={`whitespace-nowrap font-mono font-extrabold leading-none ${VALUE[severity]} transition-colors duration-500`}
          style={{ fontSize: `${VALUE_PX * valueScale}px` }}
        >
          {value}
        </span>
        {unit ? (
          <span
            className="font-mono text-[10px] font-medium leading-none"
            style={{ color: accent }}
          >
            {unit}
          </span>
        ) : null}
      </div>

      {/* Grows to absorb whatever height the row has, so the meter and caption
          stay on the tile's bottom edge. */}
      <div className="min-h-[10px] flex-1" />

      {meter}

      {/* A third of a 320dp screen leaves a tile about 9 mono characters wide at
          10px, which clips captions like "190/256 GB". Dropping a point below
          360dp buys the two characters that need, and is a better trade than
          wording every caption down to the narrowest phone. */}
      {sub ? (
        <span
          className="mt-[6px] truncate font-mono text-[9px] leading-none min-[360px]:text-[10px]"
          style={{ color: subColor }}
        >
          {sub}
        </span>
      ) : null}
    </div>
  );
}
