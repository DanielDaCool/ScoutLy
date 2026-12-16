package com.example.mainapp.Utils.DatabaseUtils;

import com.google.firebase.database.Exclude;

/**
 * Represents the User component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class User {
    private String fullName;
    private String email;
    private UserRole role;
    private String userId;

    // Required empty constructor for Firebase
    public User() {}

    public User(String fullName, String email) {
        this.fullName = fullName;
        this.email = email;
        this.role = UserRole.SCOUTER; // default role
    }

    public User(String fullName, String email, UserRole role, String userId) {
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.userId = userId;
    }

/**
 * Returns the user's full name.
 */
    public String getFullName()  { return fullName; }
/**
 * Returns the user's email address.
 */
    public String getEmail()     { return email; }
/**
 * Returns the user's role.
 */
    public UserRole getRole()    { return role; }
/**
 * Returns the user's ID.
 */
    public String getUserId()    { return userId; }
/**
 * Sets the user's ID.
 * @param userId the new user ID.
 */
    public void setUserId(String userId)     { this.userId = userId; }

    @Exclude
/**
 * Returns true if the user is an admin.
 */
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }
}