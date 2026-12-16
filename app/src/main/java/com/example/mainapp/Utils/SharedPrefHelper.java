package com.example.mainapp.Utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.mainapp.TBAHelpers.EVENTS;
import com.example.mainapp.Utils.DatabaseUtils.UserRole;

/**
 * Saves and reads user login info, district, and app launch state in shared preferences.
 */
public class SharedPrefHelper {

    private static final String PREF_NAME        = "MainAppPreferences";
    private static final String KEY_FULL_NAME    = "full_name";
    private static final String KEY_EMAIL        = "email";
    private static final String KEY_USER_ID      = "user_id";
    private static final String KEY_ROLE         = "role";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_HAS_LAUNCHED = "has_launched";
    private static final String KEY_DISTRICT     = "district";

    private final SharedPreferences prefs;
        private final SharedPreferences.Editor editor;
    private static SharedPrefHelper instance;

    private SharedPrefHelper(Context context) {
        prefs  = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();
    }

    public static SharedPrefHelper getInstance(Context context) {
        if (instance == null) instance = new SharedPrefHelper(context.getApplicationContext());
        return instance;
    }


/**
 * Saves the logged-in user's full name, email, ID, and role, and marks the user as logged in.
 * @param fullName the user's full name.
 * @param email the user's email address.
 * @param userId the user's ID.
 * @param role the user's role.
 */
    public void saveUser(String fullName, String email, String userId, UserRole role) {
        editor.putString(KEY_FULL_NAME, fullName);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_ROLE, role.name());
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.apply();
    }

/**
 * Logs the user out by clearing saved user info and marking the user as logged out.
 */
    public void logout() {
        editor.putString(KEY_FULL_NAME, "");
        editor.putString(KEY_EMAIL, "");
        editor.putString(KEY_USER_ID, "");
        editor.putString(KEY_ROLE, UserRole.SCOUTER.name());
        editor.putBoolean(KEY_IS_LOGGED_IN, false);
        editor.putString(KEY_DISTRICT, "");
        editor.apply();
    }


/**
 * Saves the selected district to shared preferences.
 * @param district the district to save.
 */
    public void saveDistrict(EVENTS district) {
        editor.putString(KEY_DISTRICT, district.name());
        editor.apply();
    }

/**
 * Returns the currently saved district, or null if no district is set.
 * @return the saved district, or null.
 */
    public EVENTS getCurrentDistrict() {
        String d = prefs.getString(KEY_DISTRICT, null);
        if (d == null || d.isEmpty()) return null;
        try { return EVENTS.valueOf(d); }
        catch (IllegalArgumentException e) { return null; }
    }


/**
 * Returns true if the app has been launched before, false otherwise.
 * @return true if the app has launched before.
 */
    public boolean hasLaunchedBefore() {
        return prefs.getBoolean(KEY_HAS_LAUNCHED, false);
    }

/**
 * Marks that the app has been launched at least once.
 */
    public void markHasLaunched() {
        editor.putBoolean(KEY_HAS_LAUNCHED, true);
        editor.apply();
    }


/**
 * Returns true if a user is currently logged in, false otherwise.
 * @return true if logged in.
 */
    public boolean isUserLoggedIn() { return prefs.getBoolean(KEY_IS_LOGGED_IN, false); }
/**
 * Returns the logged-in user's full name, or the Hebrew word for "user" if no one is logged in.
 * @return the user's full name.
 */
    public String getFullName()     { return isUserLoggedIn() ? prefs.getString(KEY_FULL_NAME, "") : "משתמש"; }
/**
 * Returns the first word of the user's full name.
 * @return the user's first name.
 */
    public String getFirstName()    { return getFullName().split(" ", 2)[0]; }
/**
 * Returns the logged-in user's email address.
 * @return the user's email.
 */
    public String getEmail()        { return prefs.getString(KEY_EMAIL, ""); }
/**
 * Returns the logged-in user's ID.
 * @return the user's ID.
 */
    public String getUserId()       { return prefs.getString(KEY_USER_ID, ""); }

/**
 * Returns the logged-in user's role, defaulting to SCOUTER if none is set.
 * @return the user's role.
 */
    public UserRole getRole() {
        try { return UserRole.valueOf(prefs.getString(KEY_ROLE, UserRole.SCOUTER.name())); }
        catch (IllegalArgumentException e) { return UserRole.SCOUTER; }
    }

/**
 * Returns true if the logged-in user's role is ADMIN, false otherwise.
 * @return true if the user is an admin.
 */
    public boolean isAdmin() { return getRole() == UserRole.ADMIN; }
}