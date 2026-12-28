package com.diasjoao.bolanatv.ui.favorite;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.diasjoao.bolanatv.R;
import com.diasjoao.bolanatv.analytics.Analytics;
import com.diasjoao.bolanatv.data.Team;
import com.diasjoao.bolanatv.data.TeamCatalog;
import com.diasjoao.bolanatv.settings.FavoriteSettings;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class FavoriteActivity extends AppCompatActivity {

    private TeamCatalog catalog;
    private ScrollView scroll;
    private LinearLayout list;
    private View currentSection, optionsSection, noResults;
    private TextView currentBadge, currentName, currentLeague, listLabel;
    private Chip chipWomen, chipYouth;

    private final Set<String> expanded = new HashSet<>(); // leagues the user has opened
    private String query = "";
    private boolean updating; // true while the code (not the user) changes the chips

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorite);

        View header = findViewById(R.id.header);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            header.setPadding(0, bars.top, 0, 0);
            v.setPadding(0, 0, 0, Math.max(bars.bottom, ime.bottom)); // keyboard pushes the list up
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        catalog = TeamCatalog.get(this);
        scroll = findViewById(R.id.scroll);
        list = findViewById(R.id.list);
        currentSection = findViewById(R.id.current_section);
        optionsSection = findViewById(R.id.options_section);
        noResults = findViewById(R.id.no_results);
        currentBadge = findViewById(R.id.current_badge);
        currentName = findViewById(R.id.current_name);
        currentLeague = findViewById(R.id.current_league);
        listLabel = findViewById(R.id.list_label);
        chipWomen = findViewById(R.id.chip_women);
        chipYouth = findViewById(R.id.chip_youth);

        // Start with the league of the current favorite open, or the first league.
        String favoriteId = FavoriteSettings.teamId(this);
        Team favorite = favoriteId == null ? null : catalog.byId(favoriteId);
        if (favorite != null) {
            expanded.add(favorite.group);
        } else if (!catalog.groups().isEmpty()) {
            expanded.add(catalog.groups().get(0).name);
        }

        chipWomen.setOnCheckedChangeListener((button, checked) -> {
            if (!updating) FavoriteSettings.setIncludeWomen(this, checked);
        });
        chipYouth.setOnCheckedChangeListener((button, checked) -> {
            if (!updating) FavoriteSettings.setIncludeYouth(this, checked);
        });

        findViewById(R.id.current_remove).setOnClickListener(v -> {
            FavoriteSettings.setTeam(this, null);
            Analytics.syncFavoriteTeam(this);
            render();
        });

        ((EditText) findViewById(R.id.search)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString();
                render();
            }
        });

        render();
    }

    private void render() {
        String favoriteId = FavoriteSettings.teamId(this);
        Team favorite = favoriteId == null ? null : catalog.byId(favoriteId);
        boolean hasFavorite = favorite != null;

        currentSection.setVisibility(hasFavorite ? View.VISIBLE : View.GONE);
        optionsSection.setVisibility(hasFavorite ? View.VISIBLE : View.GONE);
        if (hasFavorite) {
            currentBadge.setText(initials(favorite.name));
            currentName.setText(favorite.name);
            currentLeague.setText(favorite.group);
        }
        listLabel.setText(hasFavorite ? R.string.favorite_change : R.string.favorite_choose);

        updating = true;
        chipWomen.setChecked(FavoriteSettings.includeWomen(this));
        chipYouth.setChecked(FavoriteSettings.includeYouth(this));
        updating = false;

        String q = TeamCatalog.normalize(query);
        boolean searching = !q.isEmpty();

        list.removeAllViews();
        for (TeamCatalog.Group group : catalog.groups()) {
            List<Team> shown = new ArrayList<>();
            for (Team team : group.teams) {
                if (!searching || TeamCatalog.normalize(team.name).contains(q)) shown.add(team);
            }
            if (shown.isEmpty()) continue;

            boolean open = searching || expanded.contains(group.name);
            list.addView(groupHeader(group, shown.size(), open, searching));
            if (open) {
                for (Team team : shown) {
                    list.addView(teamRow(team, hasFavorite && team.id.equals(favorite.id)));
                }
            }
        }
        noResults.setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private View groupHeader(TeamCatalog.Group group, int count, boolean open, boolean searching) {
        View v = getLayoutInflater().inflate(R.layout.item_team_group, list, false);
        String title = group.country.isEmpty()
                ? group.name
                : getString(R.string.favorite_group_title, group.country, group.name);
        ((TextView) v.findViewById(R.id.title)).setText(title);
        ((TextView) v.findViewById(R.id.count)).setText(String.valueOf(count));
        v.findViewById(R.id.chevron).setRotation(open ? 180f : 0f);
        v.setOnClickListener(x -> {
            if (searching) return; // while searching, matching leagues stay open
            if (!expanded.add(group.name)) expanded.remove(group.name);
            render();
        });
        return v;
    }

    private View teamRow(Team team, boolean selected) {
        View v = getLayoutInflater().inflate(R.layout.item_team, list, false);
        ((TextView) v.findViewById(R.id.badge)).setText(initials(team.name));
        ((TextView) v.findViewById(R.id.name)).setText(team.name);
        ((RadioButton) v.findViewById(R.id.radio)).setChecked(selected);
        v.setOnClickListener(x -> {
            FavoriteSettings.setTeam(this, team.id);
            Analytics.syncFavoriteTeam(this);
            FavoriteSettings.markIntroSeen(this);
            render();
            scroll.smoothScrollTo(0, 0); // show the "O teu favorito" card that just appeared
        });
        return v;
    }

    // "Benfica" -> "BEN", "Real Madrid" -> "RM", "Paris Saint-Germain" -> "PSG"
    private static String initials(String name) {
        String[] parts = name.trim().split("[\\s\\-]+");
        StringBuilder sb = new StringBuilder();
        if (parts.length == 1) {
            sb.append(parts[0], 0, Math.min(3, parts[0].length()));
        } else {
            for (int i = 0; i < parts.length && sb.length() < 3; i++) {
                if (!parts[i].isEmpty()) sb.append(parts[i].charAt(0));
            }
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }
}
