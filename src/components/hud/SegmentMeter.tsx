const SEGMENTS = 10;

type Props = {
  /** 0..1. Values outside the range are clamped. */
  fraction: number;
  color: string;
  /** Accessible description, e.g. "RAM 68% used". Omit inside a labelled tile. */
  label?: string;
};

/**
 * Ten-cell level meter, matching the widget's meters cell-for-cell.
 *
 * The widget uses discrete cells out of necessity — RemoteViews can't retint a
 * ProgressBar's drawable, but a cell's background colour is one call — and it
 * turned out to suit the instrument-panel look better than a smooth bar, so the
 * app follows it rather than the other way round.
 *
 * A partly-filled cell rounds up: at 3% a meter that read completely empty
 * would look like a dead sensor rather than a low value.
 */
export function SegmentMeter({ fraction, color, label }: Props) {
  const clamped = Math.max(0, Math.min(1, Number.isFinite(fraction) ? fraction : 0));
  const lit = clamped <= 0 ? 0 : Math.ceil(clamped * SEGMENTS);

  return (
    <div
      className="flex w-full gap-[2px]"
      role={label ? "meter" : undefined}
      aria-label={label}
      aria-valuenow={label ? Math.round(clamped * 100) : undefined}
      aria-valuemin={label ? 0 : undefined}
      aria-valuemax={label ? 100 : undefined}
    >
      {Array.from({ length: SEGMENTS }, (_, i) => (
        <span
          key={i}
          className="h-[4px] flex-1 rounded-[1px] transition-colors duration-500"
          style={{ background: i < lit ? color : "var(--hud-track)" }}
        />
      ))}
    </div>
  );
}
