package com.pocketpumpkin.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;

/** 2x1 home screen widget for quick server status and one-tap Start / Stop. */
public class ServerWidget extends AppWidgetProvider {
    private static final String ACTION_TOGGLE = "com.pocketpumpkin.app.WIDGET_TOGGLE";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateOne(context, manager, id);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_TOGGLE.equals(intent.getAction())) {
            Intent svc = new Intent(context, ServerService.class);
            if (ServerService.busy) {
                context.startService(svc.setAction(ServerService.STOP));
            } else {
                context.startForegroundService(svc);
            }
            refreshAll(context);
        }
    }

    static void refreshAll(Context context) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            if (mgr == null) return;
            ComponentName cn = new ComponentName(context, ServerWidget.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                for (int id : ids) updateOne(context, mgr, id);
            }
        } catch (Throwable ignored) {}
    }

    private static void updateOne(Context context, AppWidgetManager manager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_server);
        String profileName = Profiles.active(context).name;
        String status = ServerService.status == null ? "Stopped" : ServerService.status;
        boolean running = "Running".equals(status);
        boolean busy = ServerService.busy;
        int playerCount = ServerService.players().size();

        views.setTextViewText(R.id.widget_title, profileName);
        if (running) {
            views.setTextViewText(R.id.widget_status,
                "Running • " + playerCount + (playerCount == 1 ? " player" : " players"));
            views.setTextColor(R.id.widget_dot, Color.rgb(22, 163, 74));
        } else if (busy) {
            views.setTextViewText(R.id.widget_status, status);
            views.setTextColor(R.id.widget_dot, Color.rgb(245, 158, 11));
        } else {
            views.setTextViewText(R.id.widget_status, "Stopped");
            views.setTextColor(R.id.widget_dot, Color.rgb(156, 163, 175));
        }
        views.setTextViewText(R.id.widget_btn, busy ? "Stop" : "Start");

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(context, 10, openIntent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        views.setOnClickPendingIntent(R.id.widget_root, openPi);

        Intent toggleIntent = new Intent(context, ServerWidget.class).setAction(ACTION_TOGGLE);
        PendingIntent togglePi = PendingIntent.getBroadcast(context, 11, toggleIntent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        views.setOnClickPendingIntent(R.id.widget_btn, togglePi);

        manager.updateAppWidget(appWidgetId, views);
    }
}
