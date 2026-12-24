import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "dev.pi0trdotsys.systemhud",
  appName: "System HUD",
  webDir: "capacitor-www",
  // The colour of the splash screen, so the page is not white before it draws itself.
  backgroundColor: "#050505",
  plugins: {
    // The app is always dark, so the clock and icons stay white also when the phone is in light mode.
    // The page has `viewport-fit=cover`. Capacitor knows it from the start, so the logo on the splash screen does not jump.
    SystemBars: { style: "DARK", initialViewportFitValueHint: "cover" },
  },
};

export default config;
