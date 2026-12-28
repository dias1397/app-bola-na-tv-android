package com.diasjoao.bolanatv.analytics;

import android.content.Context;
import android.os.Bundle;

import com.diasjoao.bolanatv.data.Team;
import com.diasjoao.bolanatv.data.TeamCatalog;
import com.diasjoao.bolanatv.settings.FavoriteSettings;
import com.google.firebase.analytics.FirebaseAnalytics;

public final class Analytics {

    private Analytics() {}

    public static void addToCalendar(Context context, String home, String away,
                                     String competition, String channel, long daysUntilKickoff) {
        Bundle params = gameParams(home, away, competition, channel, Math.max(0, daysUntilKickoff));
        log(context, "add_to_calendar", params);
    }

    public static void shareGame(Context context, String home, String away,
                                 String competition, String channel, long daysUntilKickoff) {
        Bundle params = gameParams(home, away, competition, channel, daysUntilKickoff);
        log(context, "share_game", params);
    }

    private static Bundle gameParams(String home, String away, String competition,
                                     String channel, long daysUntilKickoff) {
        Bundle params = new Bundle();
        if (home != null) params.putString("home_team", home);
        if (away != null) params.putString("away_team", away);
        if (competition != null) params.putString("competition", competition);
        if (channel != null) params.putString("channel", channel);
        if (daysUntilKickoff >= 0) params.putLong("days_until_kickoff", daysUntilKickoff);
        return params;
    }

    public static void syncFavoriteTeam(Context context) {
        Context app = context.getApplicationContext();
        String id = FavoriteSettings.teamId(app);
        Team team = id == null ? null : TeamCatalog.get(app).byId(id);
        String value = team == null ? null : team.name;

        if (value != null && value.length() > 36) {
            value = value.substring(0, 36);
        }

        FirebaseAnalytics.getInstance(app).setUserProperty("favorite_team", value);
    }

    public static void channelVisibilityChanged(Context context, String channel, boolean visible) {
        Bundle params = new Bundle();
        params.putString("channel", channel);
        params.putLong("visible", visible ? 1 : 0);
        log(context, "channel_visibility_changed", params);
    }

    private static void log(Context context, String name, Bundle params) {
        FirebaseAnalytics.getInstance(context.getApplicationContext()).logEvent(name, params);
    }
}