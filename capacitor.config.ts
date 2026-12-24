import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "dev.pi0trdotsys.systemhud",
  appName: "System HUD",
  webDir: "capacitor-www",
  // The colour of the splash screen, so the page is not white before it draws itself.
  backgroundColor: "#050505",
  plugins: {
    // The app is always dark, so the clock and icons stay white also when the phone is in light mode.
    SystemBars: { style: "DARK" },
  },
};

export default config;
