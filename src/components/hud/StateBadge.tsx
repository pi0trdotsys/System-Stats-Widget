import type { Severity } from "@/lib/severity";

type Tone = Severity | "good";

type Props = {
  children: string;
  tone: Tone;
};

/**
 * Small status pill, used where a tile has a state rather than a level — the
 * Runtime tile's charging/discharging, for instance. It occupies the same slot
 * a [SegmentMeter] would, so a tile with a state still lines up with the tiles
 * around it.
 *
 * Mirrors the widget's widget_badge_*.xml drawables: a low-alpha tint of the
 * accent for the fill, the accent itself on the border, and the text-safe
 * variant for the label.
 *
 * Note the channel order — the Android drawables are #AARRGGBB and these are
 * CSS #RRGGBBAA, so the same colour is written differently in the two places.
 */
const TONES: Record<Tone, { border: string; background: string; color: string }> = {
  good: { border: "#22c55e4d", background: "#22c55e1a", color: "var(--hud-green-text)" },
  ok: { border: "#ffffff24", background: "#ffffff14", color: "var(--hud-text-400)" },
  warn: { border: "#f59e0b4d", background: "#f59e0b1a", color: "var(--hud-amber-text)" },
  crit: { border: "#ef444459", background: "#ef44441a", color: "var(--hud-red-text)" },
};

export function StateBadge({ children, tone }: Props) {
  return (
    <span
      className="self-start whitespace-nowrap rounded border px-[5px] py-[1px] font-display text-[9px] font-bold uppercase tracking-[0.04em]"
      style={TONES[tone]}
    >
      {children}
    </span>
  );
}
