package com.diasjoao.bolanatv.analytics;

import android.content.Context;
import android.os.Bundle;

import com.google.firebase.analytics.FirebaseAnalytics;

public final class Analytics {

    private Analytics() {}

    public static void addToCalendar(Context context, String home, String away,
                                     String competition, String channel, long daysUntilKickoff) {
        Bundle params = new Bundle();
        if (home != null) params.putString("home_team", home);
        if (away != null) params.putString("away_team", away);
        if (competition != null) params.putString("competition", competition);
        if (channel != null) params.putString("channel", channel);
        params.putLong("days_until_kickoff", Math.max(0, daysUntilKickoff));
        log(context, "add_to_calendar", params);
    }

    private static void log(Context context, String name, Bundle params) {
        FirebaseAnalytics.getInstance(context.getApplicationContext()).logEvent(name, params);
    }
}