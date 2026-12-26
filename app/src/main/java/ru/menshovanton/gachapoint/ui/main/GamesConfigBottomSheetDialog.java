package ru.menshovanton.gachapoint.ui.main;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;

public class GamesConfigBottomSheetDialog {

    public static void show(@NonNull Context context, @Nullable Runnable onSaveOrDismiss) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_games_config_sheet, null);
        dialog.setContentView(sheetView);

        Preferences preferences = new Preferences(context);
        RecyclerView rv = sheetView.findViewById(R.id.rv_games_config);
        TextView tvGamesError = sheetView.findViewById(R.id.tv_games_error);
        rv.setLayoutManager(new LinearLayoutManager(context));

        List<GameType> allGames = Arrays.asList(GameType.values());
        List<GameType> enabledGames = new ArrayList<>(preferences.getEnabledGames());
        final GameType[] defaultGame = new GameType[]{preferences.getDefaultGame()};

        final GamesAdapter[] adapterRef = new GamesAdapter[1];
        GamesAdapter adapter = new GamesAdapter(context, allGames, enabledGames, defaultGame[0], new GamesAdapter.Listener() {
            @Override
            public void onGameToggled(GameType game, boolean isChecked, MaterialSwitch switchView) {
                if (!isChecked && enabledGames.size() <= 1) {
                    switchView.setChecked(true);
                    if (tvGamesError != null) {
                        tvGamesError.setVisibility(View.VISIBLE);
                    }
                    UiMessageHelper.shake(switchView);
                    return;
                }

                if (tvGamesError != null) {
                    tvGamesError.setVisibility(View.GONE);
                }

                HapticHelper.vibrate(context, 40);
                if (isChecked) {
                    if (!enabledGames.contains(game)) {
                        enabledGames.add(game);
                    }
                } else {
                    enabledGames.remove(game);
                    if (defaultGame[0] == game) {
                        defaultGame[0] = enabledGames.get(0);
                        preferences.setDefaultGame(defaultGame[0]);
                        if (adapterRef[0] != null) {
                            adapterRef[0].updateDefaultGame(defaultGame[0]);
                        }
                    }
                }

                List<GameType> ordered = new ArrayList<>();
                for (GameType g : GameType.values()) {
                    if (enabledGames.contains(g)) {
                        ordered.add(g);
                    }
                }
                enabledGames.clear();
                enabledGames.addAll(ordered);

                preferences.setEnabledGames(enabledGames);
                if (onSaveOrDismiss != null) {
                    onSaveOrDismiss.run();
                }
            }

            @Override
            public void onDefaultGameSelected(GameType game) {
                HapticHelper.vibrate(context, 40);
                defaultGame[0] = game;
                if (!enabledGames.contains(game)) {
                    enabledGames.add(game);
                    preferences.setEnabledGames(enabledGames);
                }
                preferences.setDefaultGame(game);
                if (onSaveOrDismiss != null) {
                    onSaveOrDismiss.run();
                }
            }
        });
        adapterRef[0] = adapter;

        rv.setAdapter(adapter);

        sheetView.findViewById(R.id.btn_done_games).setOnClickListener(v -> {
            HapticHelper.vibrate(context, 40);
            dialog.dismiss();
        });

        dialog.setOnDismissListener(d -> {
            if (onSaveOrDismiss != null) {
                onSaveOrDismiss.run();
            }
        });

        dialog.show();
    }

    private static class GamesAdapter extends RecyclerView.Adapter<GamesAdapter.GameViewHolder> {

        private static final Object PAYLOAD_DEFAULT_STATE = new Object();
        private static final Object PAYLOAD_ENABLED_STATE = new Object();

        interface Listener {
            void onGameToggled(GameType game, boolean isChecked, MaterialSwitch switchView);
            void onDefaultGameSelected(GameType game);
        }

        private final Context context;
        private final List<GameType> games;
        private final List<GameType> enabledGames;
        private GameType defaultGame;
        private final Listener listener;

        GamesAdapter(Context context, List<GameType> games, List<GameType> enabledGames, GameType defaultGame, Listener listener) {
            this.context = context;
            this.games = games;
            this.enabledGames = enabledGames;
            this.defaultGame = defaultGame;
            this.listener = listener;
        }

        void updateDefaultGame(GameType newDefault) {
            if (this.defaultGame == newDefault) return;
            GameType oldDefault = this.defaultGame;
            this.defaultGame = newDefault;
            for (int i = 0; i < games.size(); i++) {
                GameType g = games.get(i);
                if (g == oldDefault || g == newDefault) {
                    notifyItemChanged(i, PAYLOAD_DEFAULT_STATE);
                }
            }
        }

        @NonNull
        @Override
        public GameViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_game_config, parent, false);
            return new GameViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull GameViewHolder holder, int position, @NonNull List<Object> payloads) {
            if (payloads.isEmpty()) {
                onBindViewHolder(holder, position);
                return;
            }
            GameType game = games.get(position);
            if (payloads.contains(PAYLOAD_DEFAULT_STATE)) {
                bindDefaultState(holder, defaultGame == game);
            }
            if (payloads.contains(PAYLOAD_ENABLED_STATE)) {
                boolean isEnabled = enabledGames.contains(game);
                if (holder.switchGameEnabled.isChecked() != isEnabled) {
                    holder.switchGameEnabled.setChecked(isEnabled);
                }
            }
        }

        @Override
        public void onBindViewHolder(@NonNull GameViewHolder holder, int position) {
            GameType game = games.get(position);
            holder.ivGameIcon.setImageResource(game.getCurrencyIconResId());
            holder.tvGameTitle.setText(context.getString(game.getNameResId()));

            boolean isEnabled = enabledGames.contains(game);
            boolean isDefault = (defaultGame == game);

            holder.switchGameEnabled.setOnCheckedChangeListener(null);
            holder.switchGameEnabled.setChecked(isEnabled);
            holder.switchGameEnabled.jumpDrawablesToCurrentState();
            holder.switchGameEnabled.setOnCheckedChangeListener((btn, isChecked) ->
                    listener.onGameToggled(game, isChecked, holder.switchGameEnabled));

            holder.itemView.setOnClickListener(v -> holder.switchGameEnabled.toggle());

            bindDefaultState(holder, isDefault);

            holder.btnDefaultStar.setOnClickListener(v -> {
                if (defaultGame == game) return;
                GameType oldDefault = defaultGame;
                defaultGame = game;
                boolean wasDisabled = !enabledGames.contains(game);
                listener.onDefaultGameSelected(game);
                for (int i = 0; i < games.size(); i++) {
                    GameType g = games.get(i);
                    if (g == oldDefault || g == game) {
                        notifyItemChanged(i, PAYLOAD_DEFAULT_STATE);
                    }
                    if (wasDisabled && g == game) {
                        notifyItemChanged(i, PAYLOAD_ENABLED_STATE);
                    }
                }
            });
        }

        private void bindDefaultState(@NonNull GameViewHolder holder, boolean isDefault) {
            holder.tvDefaultBadge.setVisibility(isDefault ? View.VISIBLE : View.GONE);
            int starTint = ContextCompat.getColor(context, isDefault ? R.color.check : R.color.text_secondary);
            holder.btnDefaultStar.setColorFilter(starTint);
        }

        @Override
        public int getItemCount() {
            return games.size();
        }

        static class GameViewHolder extends RecyclerView.ViewHolder {
            final ImageView ivGameIcon;
            final TextView tvGameTitle;
            final TextView tvDefaultBadge;
            final ImageButton btnDefaultStar;
            final MaterialSwitch switchGameEnabled;

            GameViewHolder(@NonNull View itemView) {
                super(itemView);
                ivGameIcon = itemView.findViewById(R.id.iv_game_icon);
                tvGameTitle = itemView.findViewById(R.id.tv_game_title);
                tvDefaultBadge = itemView.findViewById(R.id.tv_default_badge);
                btnDefaultStar = itemView.findViewById(R.id.btn_default_star);
                switchGameEnabled = itemView.findViewById(R.id.switch_game_enabled);
            }
        }
    }
}
