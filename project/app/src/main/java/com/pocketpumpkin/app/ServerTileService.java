package com.pocketpumpkin.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile for one-tap server Start / Stop. */
public class ServerTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        Intent svc = new Intent(this, ServerService.class);
        if (ServerService.busy) {
            startService(svc.setAction(ServerService.STOP));
        } else {
            startForegroundService(svc);
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        String status = ServerService.status == null ? "Stopped" : ServerService.status;
        boolean running = "Running".equals(status);
        boolean busy = ServerService.busy;
        tile.setLabel("Pumpkin");
        if (running) {
            tile.setState(Tile.STATE_ACTIVE);
            int n = ServerService.players().size();
            if (Build.VERSION.SDK_INT >= 29) {
                tile.setSubtitle(n + (n == 1 ? " player" : " players"));
            }
        } else if (busy) {
            tile.setState(Tile.STATE_ACTIVE);
            if (Build.VERSION.SDK_INT >= 29) {
                tile.setSubtitle(status);
            }
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            if (Build.VERSION.SDK_INT >= 29) {
                tile.setSubtitle(Profiles.active(this).name);
            }
        }
        tile.updateTile();
    }

    static void requestRefresh(Context context) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, ServerTileService.class));
        } catch (Throwable ignored) {}
    }
}
