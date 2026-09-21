import type { ReactNode } from "react";

type Props = {
  title: string;
  /** Rendered at the right end of the title bar, e.g. a refresh control. */
  action?: ReactNode;
  children: ReactNode;
};

/**
 * macOS-style window chrome: rounded panel, title bar with traffic lights and a
 * centred title. Mirrors the widget's own chrome (widget_window.xml +
 * widget_titlebar.xml) so the app and the home-screen widget read as the same
 * object.
 *
 * The three dots are deliberately decorative — this window has nothing to
 * close, minimise or zoom — so they're marked aria-hidden and are not buttons.
 */
export function WindowFrame({ title, action, children }: Props) {
  return (
    <div className="overflow-hidden rounded-[18px] border border-[var(--hud-window-border)] bg-[var(--hud-window)]">
      <div className="relative flex h-9 items-center gap-2 border-b border-[var(--hud-titlebar-line)] bg-[var(--hud-titlebar)] px-3">
        <div className="flex shrink-0 items-center gap-[6px]" aria-hidden>
          <span className="size-[10px] rounded-full bg-[var(--hud-dot-close)]" />
          <span className="size-[10px] rounded-full bg-[var(--hud-dot-min)]" />
          <span className="size-[10px] rounded-full bg-[var(--hud-dot-max)]" />
        </div>

        {/* Absolutely positioned so the title stays centred on the window
            regardless of how wide the dots and the action end up being. */}
        <span className="pointer-events-none absolute inset-x-0 text-center font-mono text-[11px] font-bold text-[var(--hud-text-400)]">
          {title}
        </span>

        <div className="ml-auto shrink-0">{action}</div>
      </div>

      {children}
    </div>
  );
}
