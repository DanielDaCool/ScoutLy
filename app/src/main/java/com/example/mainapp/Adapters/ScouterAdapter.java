package com.example.mainapp.Adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mainapp.R;
import com.example.mainapp.Utils.DatabaseUtils.User;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Represents the ScouterAdapter component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class ScouterAdapter extends RecyclerView.Adapter<ScouterAdapter.ScouterViewHolder> {

    private ArrayList<User> scouters;
    private OnScouterClickListener listener;
    private HashMap<String, Integer> pendingCounts = new HashMap<>();

    public interface OnScouterClickListener {
        void onScouterClick(User scouter);
    }

    public ScouterAdapter(ArrayList<User> scouters) { this.scouters = scouters; }

/**
 * Sets the listener that runs when a scouter row is tapped.
 * @param l the listener to call on a tap.
 */
    public void setOnScouterClickListener(OnScouterClickListener l) { this.listener = l; }

/**
 * Replaces the list of scouters and refreshes the list on screen.
 * @param newList the new list of scouters to show.
 */
    public void updateData(ArrayList<User> newList) {
        this.scouters = newList;
        notifyDataSetChanged();
    }

/**
 * Stores how many open tasks a scouter has and refreshes the list on screen.
 * @param userId the scouter's id.
 * @param count the number of open tasks.
 */
    public void setPendingCount(String userId, int count) {
        pendingCounts.put(userId, count);
        notifyDataSetChanged();
    }

    @NonNull @Override
/**
 * Inflates the layout for one scouter row.
 * @param parent the view group the row goes into.
 * @param viewType the type of view to create.
 * @return a holder for the new scouter row.
 */
    public ScouterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_scouter, parent, false);
        return new ScouterViewHolder(v);
    }

    @Override
/**
 * Fills one scouter row with the scouter's name and email,
 * then shows their open task count.
 * @param holder the row view holder to fill.
 * @param position the position of the scouter in the list.
 */
    public void onBindViewHolder(@NonNull ScouterViewHolder holder, int position) {
        User scouter = scouters.get(position);
        holder.bind(scouter);

        // Set count AFTER bind() so it is not overwritten
        Integer count = pendingCounts.get(scouter.getUserId());
        holder.tvPendingCount.setText(count != null ? count + " משימות פתוחות" : "טוען...");
    }

    @Override public int getItemCount() { return scouters.size(); }

    public class ScouterViewHolder extends RecyclerView.ViewHolder {
        private TextView tvName, tvEmail;
        public  TextView tvPendingCount;

        public ScouterViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName         = itemView.findViewById(R.id.tvScouterName);
            tvEmail        = itemView.findViewById(R.id.tvScouterEmail);
            tvPendingCount = itemView.findViewById(R.id.tvPendingCount);
        }

/**
 * Fills a scouter row with that scouter's name and email,
 * and sets up the tap listener.
 * @param scouter the scouter to show.
 */
        public void bind(User scouter) {
            tvName.setText(scouter.getFullName());
            tvEmail.setText(scouter.getEmail());
            // tvPendingCount is set in onBindViewHolder — NOT here
            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onScouterClick(scouter);
            });
        }
    }
}