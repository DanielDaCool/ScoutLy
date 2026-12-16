package com.example.mainapp.Adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mainapp.R;
import com.example.mainapp.Utils.Game;

import java.util.List;

/**
 * Represents the GameAdapter component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class GameAdapter extends RecyclerView.Adapter<GameAdapter.GameViewHolder> {

    private List<Game> games;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(Game game, int position);
    }

    public GameAdapter(List<Game> games) {
        this.games = games;
    }

/**
 * Sets the listener that runs when a game row is tapped.
 * @param listener the listener to call on a tap.
 */
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
/**
 * Inflates the layout for one game row.
 * @param parent the view group the row goes into.
 * @param viewType the type of view to create.
 * @return a holder for the new game row.
 */
    public GameViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.game_layout, parent, false);
        return new GameViewHolder(view);
    }

    @Override
/**
 * Fills one game row with that game's title and description,
 * and sets up the tap listener.
 * @param holder the row view holder to fill.
 * @param position the position of the game in the list.
 */
    public void onBindViewHolder(@NonNull GameViewHolder holder, int position) {
        Game game = games.get(position);
        holder.bind(game, position);
    }

    @Override
/**
 * Returns how many games are in the list.
 * @return the number of games shown.
 */
    public int getItemCount() {
        return games.size();
    }

    public class GameViewHolder extends RecyclerView.ViewHolder {
        private TextView gameTitle;
        private TextView gameDescription;

        public GameViewHolder(@NonNull View itemView) {
            super(itemView);
            gameTitle = itemView.findViewById(R.id.item_title);
            gameDescription = itemView.findViewById(R.id.item_description);
        }

/**
 * Fills a game row with that game's title and description,
 * and sets up the tap listener.
 * @param game the game to show.
 * @param position the position of the game in the list.
 */
        public void bind(Game game, int position) {
            gameTitle.setText(game.getGameTitle());
            gameDescription.setText(game.getDescription());

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onItemClick(game, position);
                }
            });
        }
    }
}