type Props = {
  data: number[];
  color?: string;
  height?: number;
  fill?: boolean;
  /** Shown in place of the line while there aren't yet two samples to join. */
  placeholder?: string;
};

/**
 * Trend line over the last N samples.
 *
 * Only the app draws these: it polls once a second and stays mounted, so its
 * history is genuinely continuous. The widget has no counterpart because its
 * process is torn down between ~30s ticks, and stitching a line out of samples
 * taken half a minute apart across process deaths would imply a resolution the
 * data doesn't have.
 */
export function Sparkline({
  data,
  color = "#22c55e",
  height = 24,
  fill = true,
  placeholder = "collecting…",
}: Props) {
  // One point is not a trend, and a single-point path renders as nothing at
  // all — say so instead of drawing an empty box. This is what the first
  // second on a real device looks like, since the simulated seed is discarded
  // as soon as a measured reading arrives (see useSystemStats).
  if (data.length < 2) {
    return (
      <div
        className="flex items-center font-mono text-[10px] text-[var(--hud-text-700)]"
        style={{ height }}
      >
        {placeholder}
      </div>
    );
  }

  const w = 100;
  const h = height;
  const min = Math.min(...data);
  const max = Math.max(...data);
  // A flat series has no range to normalise against; 1 puts it on the baseline
  // rather than dividing by zero.
  const range = max - min || 1;
  const step = w / (data.length - 1);
  const points = data.map((v, i) => {
    const x = i * step;
    const y = h - ((v - min) / range) * (h - 2) - 1;
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });
  const line = `M ${points.join(" L ")}`;
  const area = `${line} L ${w},${h} L 0,${h} Z`;

  return (
    <svg viewBox={`0 0 ${w} ${h}`} preserveAspectRatio="none" className="w-full" style={{ height }}>
      {fill && <path d={area} fill={color} opacity={0.15} />}
      <path
        d={line}
        fill="none"
        stroke={color}
        strokeWidth={1.2}
        vectorEffect="non-scaling-stroke"
      />
    </svg>
  );
}
