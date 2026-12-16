package com.example.mainapp.Adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.mainapp.Screens.Predictions.GamePredictionFragment;
import com.example.mainapp.Screens.Predictions.ManualPredictionFragment;

/**
 * Represents the PredictionPageAdapter component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class PredictionPageAdapter extends FragmentStateAdapter {

    public PredictionPageAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }

    @NonNull
    @Override
/**
 * Returns the fragment for the given page position.
 * Position 0 is game prediction; position 1 is manual prediction.
 * @param position the page position.
 * @return the fragment to show on that page.
 */
    public Fragment createFragment(int position) {
        if (position == 0) {
            return new GamePredictionFragment();
        } else {
            return new ManualPredictionFragment();
        }
    }

    @Override
/**
 * Returns the number of pages in the view pager.
 * @return always 2 (game prediction and manual prediction).
 */
    public int getItemCount() {
        return 2;
    }
}