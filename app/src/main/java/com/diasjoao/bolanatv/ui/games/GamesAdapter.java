package com.diasjoao.bolanatv.ui.games;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.diasjoao.bolanatv.R;
import com.diasjoao.bolanatv.data.Game;
import com.diasjoao.bolanatv.settings.FavoriteSettings;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/** One day's list: games, the favorite section headers and the first-use card. */
public class GamesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onGameClick(Game game);
        void onChooseFavorite();
        void onDismissIntro();
    }

    static final class Item {
        static final int GAME = 0, SECTION = 1, INTRO = 2;

        final int type;
        final Game game;
        final int favoriteSide; // FavoriteSettings.NONE / HOME / AWAY
        final String text;
        final boolean favoriteSection;

        private Item(int type, Game game, int favoriteSide, String text, boolean favoriteSection) {
            this.type = type;
            this.game = game;
            this.favoriteSide = favoriteSide;
            this.text = text;
            this.favoriteSection = favoriteSection;
        }

        static Item game(Game game, int favoriteSide) {
            return new Item(GAME, game, favoriteSide, null, false);
        }

        static Item section(String text, boolean favorite) {
            return new Item(SECTION, null, FavoriteSettings.NONE, text, favorite);
        }

        static Item intro() {
            return new Item(INTRO, null, FavoriteSettings.NONE, null, false);
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    GamesAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<Item> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    /** Re-binds the rows so the time hints update. */
    void refresh() {
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case Item.SECTION:
                return new SectionVH(inflater.inflate(R.layout.item_section, parent, false));
            case Item.INTRO:
                return new IntroVH(inflater.inflate(R.layout.item_favorite_intro, parent, false));
            default:
                return new GameVH(inflater.inflate(R.layout.item_game, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Item item = items.get(position);
        if (holder instanceof GameVH) {
            bindGame((GameVH) holder, item);
        } else if (holder instanceof SectionVH) {
            bindSection((SectionVH) holder, item);
        } else if (holder instanceof IntroVH) {
            IntroVH h = (IntroVH) holder;
            h.choose.setOnClickListener(v -> listener.onChooseFavorite());
            h.dismiss.setOnClickListener(v -> listener.onDismissIntro());
        }
    }

    private void bindSection(SectionVH h, Item item) {
        Context c = h.itemView.getContext();
        int color = color(c, item.favoriteSection ? R.color.bp_accent : R.color.bp_on_surface_muted);
        h.text.setText(item.text);
        h.text.setTextColor(color);
        star(h.text, item.favoriteSection, color);
    }

    private void bindGame(GameVH h, Item item) {
        Game g = item.game;
        Context c = h.itemView.getContext();
        boolean favorite = item.favoriteSide != FavoriteSettings.NONE;

        h.time.setText(g.getTime());
        h.competition.setText(g.getCompetition());
        h.home.setText(g.getHome());
        h.away.setText(g.getAway());
        h.channel.setText(g.getChannel());

        String hint = TimeHints.hintFor(c, g);
        if (hint == null) {
            h.hint.setVisibility(View.GONE);
        } else {
            h.hint.setText(hint);
            h.hint.setVisibility(View.VISIBLE);
        }

        ChannelStyle style = ChannelStyle.of(c, g.getChannel());
        ViewCompat.setBackgroundTintList(h.channel, ColorStateList.valueOf(style.background));
        h.channel.setTextColor(style.text);

        // Favorite styling: outline, tinted band with a star, favorite team in the accent color.
        h.card.setStrokeColor(color(c, R.color.bp_fav_outline));
        h.card.setStrokeWidth(favorite ? dp(c, 1.5f) : 0);
        int bandText = color(c, favorite ? R.color.bp_fav_band_text : R.color.bp_band_text);
        h.competition.setBackgroundColor(color(c, favorite ? R.color.bp_fav_band : R.color.bp_band));
        h.competition.setTextColor(bandText);
        star(h.competition, favorite, bandText);
        styleTeam(h.home, item.favoriteSide == FavoriteSettings.HOME);
        styleTeam(h.away, item.favoriteSide == FavoriteSettings.AWAY);

        String description = c.getString(R.string.row_description,
                g.getTime(), g.getHome(), g.getAway(), g.getCompetition(), g.getChannel());
        if (hint != null) description += " " + hint + ".";
        if (favorite) description += " " + c.getString(R.string.row_favorite_suffix);
        h.itemView.setContentDescription(description);
        h.itemView.setOnClickListener(v -> listener.onGameClick(g));
    }

    private static void styleTeam(TextView tv, boolean favorite) {
        Context c = tv.getContext();
        int color = color(c, favorite ? R.color.bp_accent : R.color.bp_on_surface);
        tv.setTextColor(color);
        star(tv, favorite, color);
    }

    private static void star(TextView tv, boolean show, int tint) {
        tv.setCompoundDrawablesRelativeWithIntrinsicBounds(show ? R.drawable.ic_star : 0, 0, 0, 0);
        tv.setCompoundDrawablePadding(show ? dp(tv.getContext(), 5) : 0);
        TextViewCompat.setCompoundDrawableTintList(tv, ColorStateList.valueOf(tint));
    }

    private static int color(Context c, int res) {
        return ContextCompat.getColor(c, res);
    }

    private static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class GameVH extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView time, hint, competition, home, away, channel;

        GameVH(@NonNull View v) {
            super(v);
            card = (MaterialCardView) v;
            time = v.findViewById(R.id.time);
            hint = v.findViewById(R.id.hint);
            competition = v.findViewById(R.id.competition);
            home = v.findViewById(R.id.home);
            away = v.findViewById(R.id.away);
            channel = v.findViewById(R.id.channel);
        }
    }

    static class SectionVH extends RecyclerView.ViewHolder {
        final TextView text;

        SectionVH(@NonNull View v) {
            super(v);
            text = (TextView) v;
        }
    }

    static class IntroVH extends RecyclerView.ViewHolder {
        final View choose, dismiss;

        IntroVH(@NonNull View v) {
            super(v);
            choose = v.findViewById(R.id.intro_choose);
            dismiss = v.findViewById(R.id.intro_dismiss);
        }
    }
}