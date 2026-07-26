import type { ReactNode } from "react";

type Props = {
  label: string;
  children: ReactNode;
};

export function StatCard({ label, children }: Props) {
  return (
    <div className="bg-[#111112] border border-white/5 p-3 rounded-sm flex flex-col justify-between h-32">
      <span className="text-[9px] font-bold uppercase tracking-wider text-zinc-500 font-mono">
        {label}
      </span>
      {children}
    </div>
  );
}
