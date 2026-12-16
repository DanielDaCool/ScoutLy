package com.example.mainapp.Adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mainapp.R;
import com.example.mainapp.Utils.DatabaseUtils.Assignment;

import java.util.ArrayList;

/**
 * Represents the AssignmentAdapter component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class AssignmentAdapter extends RecyclerView.Adapter<AssignmentAdapter.AssignmentViewHolder> {

    private ArrayList<Assignment> assignments;
    private OnAssignmentClickListener listener;

    public interface OnAssignmentClickListener {
        void onAssignmentClick(Assignment assignment);
    }

    public AssignmentAdapter(ArrayList<Assignment> assignments) {
        this.assignments = assignments;
    }

/**
 * Sets the listener that runs when an assignment row is tapped.
 * @param listener the listener to call on a tap.
 */
    public void setOnAssignmentClickListener(OnAssignmentClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
/**
 * Inflates the layout for one assignment row.
 * @param parent the view group the row goes into.
 * @param viewType the type of view to create.
 * @return a holder for the new assignment row.
 */
    public AssignmentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_assignment, parent, false);
        return new AssignmentViewHolder(view);
    }

    @Override
/**
 * Fills one assignment row with the game number and team number,
 * and sets up the tap listener.
 * @param holder the row view holder to fill.
 * @param position the position of the assignment in the list.
 */
    public void onBindViewHolder(@NonNull AssignmentViewHolder holder, int position) {
        Assignment assignment = assignments.get(position);
        holder.bind(assignment);
    }

    @Override
/**
 * Returns how many assignments are in the list.
 * @return the number of assignments shown.
 */
    public int getItemCount() {
        return assignments.size();
    }


/**
 * Removes the assignment that matches the given key, if any.
 * @param key the key of the assignment to remove.
 */
    public void removeByKey(String key) {
        for (int i = 0; i < assignments.size(); i++) {
            if (assignments.get(i).getKey().equals(key)) {
                assignments.remove(i);
                notifyItemRemoved(i);
                return;
            }
        }
    }

    public class AssignmentViewHolder extends RecyclerView.ViewHolder {

        private TextView tvGameNumber;
        private TextView tvTeamNumber;

        public AssignmentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvGameNumber = itemView.findViewById(R.id.tvAssignmentGame);
            tvTeamNumber = itemView.findViewById(R.id.tvAssignmentTeam);
        }

/**
 * Fills an assignment row with that assignment's game number
 * and team number.
 * @param assignment the assignment to show.
 */
        public void bind(Assignment assignment) {
            tvGameNumber.setText("משחק " + assignment.getGameNumber());
            tvTeamNumber.setText("#" + assignment.getTeamNumber());

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onAssignmentClick(assignment);
            });
        }
    }
}