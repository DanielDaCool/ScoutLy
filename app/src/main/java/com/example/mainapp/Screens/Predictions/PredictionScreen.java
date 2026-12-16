package com.example.mainapp.Screens.Predictions;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.example.mainapp.Adapters.PredictionPageAdapter;
import com.example.mainapp.R;
import com.example.mainapp.Utils.InternetUtils;

/**
 * Represents the PredictionScreen component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class PredictionScreen extends AppCompatActivity {

    private ViewPager2 viewPager;
    private TextView tvHeader, tabGame, tabManual, btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_prediction_screen);

        if (!InternetUtils.checkConnection(this, this::finish)) return;

        tvHeader  = findViewById(R.id.tvHeader);
        tabGame   = findViewById(R.id.tabGame);
        tabManual = findViewById(R.id.tabManual);
        btnBack   = findViewById(R.id.btnBack);
        viewPager = findViewById(R.id.viewPager);

        PredictionPageAdapter adapter = new PredictionPageAdapter(this);
        viewPager.setAdapter(adapter);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
/**
 * Updates the header and tab colors when the user swipes between
 * the game prediction and manual prediction tabs.
 * @param position the newly selected tab position.
 */
            public void onPageSelected(int position) {
                if (position == 0) {
                    tvHeader.setText("חיזוי לפי משחק");
                    tabGame.setTextColor(0xFFC084FC);
                    tabGame.setBackgroundResource(R.drawable.tab_selected_bg);
                    tabManual.setTextColor(0xFF4A3F5C);
                    tabManual.setBackgroundResource(0);
                } else {
                    tvHeader.setText("חיזוי ידני");
                    tabManual.setTextColor(0xFFC084FC);
                    tabManual.setBackgroundResource(R.drawable.tab_selected_bg);
                    tabGame.setTextColor(0xFF4A3F5C);
                    tabGame.setBackgroundResource(0);
                }
            }
        });

        // Tab click listeners
        tabGame.setOnClickListener(v -> viewPager.setCurrentItem(0, true));
        tabManual.setOnClickListener(v -> viewPager.setCurrentItem(1, true));

        btnBack.setOnClickListener(v -> finish());
    }
}