package dev.pi0trdotsys.systemhud;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

import dev.pi0trdotsys.systemhud.update.AppUpdatePlugin;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SystemStatsPlugin.class);
        registerPlugin(AppUpdatePlugin.class);
        AppSplash.show(this);
        super.onCreate(savedInstanceState);
    }
}
