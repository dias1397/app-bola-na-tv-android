package com.diasjoao.bolanatv.ui.games;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.diasjoao.bolanatv.R;
import com.diasjoao.bolanatv.data.Game;
import com.diasjoao.bolanatv.data.Team;
import com.diasjoao.bolanatv.data.TeamCatalog;
import com.diasjoao.bolanatv.settings.ChannelSettings;
import com.diasjoao.bolanatv.settings.FavoriteSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class DayPagerAdapter extends RecyclerView.Adapter<DayPagerAdapter.PageVH> {

    public interface Listener extends GamesAdapter.Listener {
        void onRefresh();
        void onEditChannels();
        void onShowAllChannels();
    }

    /** Everything a page needs from the saved settings. Compared to skip useless redraws. */
    private static final class Snapshot {
        final Set<String> hidden;
        final String favoriteId;
        final boolean women, youth, showIntro;

        private Snapshot(Set<String> hidden, String favoriteId,
                         boolean women, boolean youth, boolean showIntro) {
            this.hidden = hidden;
            this.favoriteId = favoriteId;
            this.women = women;
            this.youth = youth;
            this.showIntro = showIntro;
        }

        static Snapshot read(Context c) {
            String id = FavoriteSettings.teamId(c);
            if (id != null && TeamCatalog.get(c).byId(id) == null) id = null; // team left the catalog
            return new Snapshot(ChannelSettings.hiddenKeys(c), id,
                    FavoriteSettings.includeWomen(c), FavoriteSettings.includeYouth(c),
                    FavoriteSettings.shouldShowIntro(c));
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Snapshot)) return false;
            Snapshot s = (Snapshot) o;
            return hidden.equals(s.hidden) && Objects.equals(favoriteId, s.favoriteId)
                    && women == s.women && youth == s.youth && showIntro == s.showIntro;
        }

        @Override
        public int hashCode() {
            return Objects.hash(hidden, favoriteId, women, youth, showIntro);
        }
    }

    private final Context context;
    private final Listener listener;
    private final List<List<Game>> days = new ArrayList<>();
    private Snapshot snapshot;

    public DayPagerAdapter(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        this.snapshot = Snapshot.read(this.context);
    }

    /** All games of each day, unfiltered. The filters and favorites are applied when binding. */
    public void submit(List<List<Game>> newDays) {
        days.clear();
        days.addAll(newDays);
        snapshot = Snapshot.read(context);
        notifyDataSetChanged();
    }

    /** Call when settings may have changed (channels, favorite, first-use card). */
    public void refreshSettings() {
        Snapshot fresh = Snapshot.read(context);
        if (fresh.equals(snapshot)) return;
        snapshot = fresh;
        notifyDataSetChanged();
    }

    public void refreshHints() {
        if (!days.isEmpty()) notifyItemRangeChanged(0, days.size(), "hints");
    }

    @NonNull
    @Override
    public PageVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.page_day, parent, false);
        return new PageVH(v, listener);
    }

    @Override
    public void onBindViewHolder(@NonNull PageVH h, int position) {
        List<Game> all = days.get(position);
        TeamCatalog catalog = TeamCatalog.get(context);
        Team favorite = snapshot.favoriteId == null ? null : catalog.byId(snapshot.favoriteId);

        List<GamesAdapter.Item> favorites = new ArrayList<>();
        List<GamesAdapter.Item> others = new ArrayList<>();
        for (Game g : all) {
            int side = FavoriteSettings.sideOf(catalog, snapshot.favoriteId,
                    snapshot.women, snapshot.youth, g);
            if (side != FavoriteSettings.NONE) {
                favorites.add(GamesAdapter.Item.game(g, side)); // favorites ignore hidden channels
            } else if (ChannelSettings.isVisible(snapshot.hidden, g)) {
                others.add(GamesAdapter.Item.game(g, FavoriteSettings.NONE));
            }
        }

        List<GamesAdapter.Item> items = new ArrayList<>();
        if (snapshot.showIntro) items.add(GamesAdapter.Item.intro());
        if (!favorites.isEmpty()) {
            items.add(GamesAdapter.Item.section(favorite != null ? favorite.name : "", true));
            items.addAll(favorites);
            if (!others.isEmpty()) {
                items.add(GamesAdapter.Item.section(context.getString(R.string.section_others), false));
            }
        }
        items.addAll(others);
        h.adapter.submit(items);

        // Only when the day HAS games and every one of them is hidden by the user's channels.
        boolean allHidden = favorites.isEmpty() && others.isEmpty() && !all.isEmpty();
        h.list.setVisibility(allHidden ? View.GONE : View.VISIBLE);
        h.emptyView.setVisibility(allHidden ? View.VISIBLE : View.GONE);
        if (allHidden) {
            h.emptyMessage.setText(context.getResources().getQuantityString(
                    R.plurals.channels_empty_message, all.size(), all.size()));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PageVH h, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            onBindViewHolder(h, position);
        } else {
            h.adapter.refresh(); // only the time hints changed
        }
    }

    @Override
    public int getItemCount() {
        return days.size();
    }

    static class PageVH extends RecyclerView.ViewHolder {
        final GamesAdapter adapter;
        final RecyclerView list;
        final View emptyView;
        final TextView emptyMessage;

        PageVH(@NonNull View v, Listener listener) {
            super(v);
            adapter = new GamesAdapter(listener);
            list = v.findViewById(R.id.list);
            list.setLayoutManager(new LinearLayoutManager(v.getContext()));
            list.setAdapter(adapter);

            // A diagonal scroll must not turn into a swipe to the next day: the day pager only
            // takes over when the first movement is clearly horizontal.
            list.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
                private float startX, startY;
                private boolean decided;

                @Override
                public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            startX = e.getX();
                            startY = e.getY();
                            decided = false;
                            rv.getParent().requestDisallowInterceptTouchEvent(true);
                            break;

                        case MotionEvent.ACTION_MOVE:
                            if (decided) break;
                            float dx = Math.abs(e.getX() - startX);
                            float dy = Math.abs(e.getY() - startY);
                            int slop = ViewConfiguration.get(rv.getContext()).getScaledTouchSlop();
                            if (dx > slop || dy > slop) {
                                decided = true;
                                if (dx > dy * 1.5f) { // clearly horizontal: let the pager change day
                                    rv.getParent().requestDisallowInterceptTouchEvent(false);
                                }
                            }
                            break;
                    }
                    return false; // only observes, the list still handles the touch
                }
            });

            emptyView = v.findViewById(R.id.channels_empty);
            emptyMessage = v.findViewById(R.id.channels_empty_message);
            v.findViewById(R.id.channels_edit).setOnClickListener(x -> listener.onEditChannels());
            v.findViewById(R.id.channels_show_all).setOnClickListener(x -> listener.onShowAllChannels());

            SwipeRefreshLayout swipe = v.findViewById(R.id.swipe);
            swipe.setColorSchemeResources(R.color.bp_accent);
            swipe.setProgressBackgroundColorSchemeResource(R.color.bp_surface);
            swipe.setOnRefreshListener(listener::onRefresh);
            // The container is a FrameLayout, so tell the swipe layout when the LIST is scrolled.
            swipe.setOnChildScrollUpCallback((parent, child) -> list.canScrollVertically(-1));
        }
    }
}