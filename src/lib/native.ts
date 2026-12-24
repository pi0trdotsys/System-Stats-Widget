import { registerPlugin } from "@capacitor/core";
import type { SystemStatsPlugin } from "@/hooks/useSystemStats";
import type { LanguagePlugin } from "@/lib/i18n";

/** SystemStatsPlugin.kt. Absent on the web, where every call is rejected. */
export const SystemStatsNative = registerPlugin<SystemStatsPlugin & LanguagePlugin>("SystemStats");
