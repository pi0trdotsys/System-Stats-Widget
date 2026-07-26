type Props = {
  value: number; // 0-100
  color?: string;
  glow?: boolean;
};

export function BarMeter({ value, color = "#22c55e", glow = true }: Props) {
  const v = Math.max(0, Math.min(100, value));
  return (
    <div className="w-full h-1 bg-zinc-800 rounded-full overflow-hidden">
      <div
        className="h-full transition-[width] duration-700 ease-out"
        style={{
          width: `${v}%`,
          background: color,
          boxShadow: glow ? `0 0 8px ${color}88` : undefined,
        }}
      />
    </div>
  );
}
