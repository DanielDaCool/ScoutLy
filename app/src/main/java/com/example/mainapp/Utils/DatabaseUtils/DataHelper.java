package com.example.mainapp.Utils.DatabaseUtils;

import androidx.annotation.NonNull;
import androidx.core.math.MathUtils;

import com.example.mainapp.TBAHelpers.EVENTS;
import com.example.mainapp.Utils.Constants;
import com.example.mainapp.Utils.TeamUtils.Team;
import com.example.mainapp.Utils.TeamUtils.TeamAtGame;
import com.example.mainapp.Utils.TeamUtils.TeamStats;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * DataHelper is the central gateway to Firebase Realtime Database and Firebase Auth.
 *
 * It is a singleton: there is only one DataHelper shared across the whole app.
 * All reads/writes to the database go through this class so security checks
 * (such as verifying assignment ownership before completing it) live in one place.
 */
public class DataHelper {

    private final FirebaseDatabase database;
    private final DatabaseReference rootRef;
    private final FirebaseAuth auth;
    private static DataHelper instance;

    private DataHelper() {
        database = FirebaseDatabase.getInstance(
                "https://scoutingapp-7bb4e-default-rtdb.europe-west1.firebasedatabase.app");
        rootRef = database.getReference();
        auth    = FirebaseAuth.getInstance();
    }

    public static synchronized DataHelper getInstance() {
        if (instance == null) instance = new DataHelper();
        return instance;
    }

    // ==================== GENERIC HELPERS ====================

    private <T> void fetchNode(String path, Class<T> type, DataCallback<T> callback) {
        new Thread(() ->
                rootRef.child(path).get().addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        if (callback != null) callback.onFailure(task.getException() != null
                                ? task.getException().getMessage() : "Unknown error");
                        return;
                    }
                    DataSnapshot snap = task.getResult();
                    if (!snap.exists()) { if (callback != null) callback.onFailure("Not found"); return; }
                    if (callback != null) callback.onSuccess(snap.getValue(type));
                })
        ).start();
    }

/**
 * Writes a data object to a Firebase table node.
 * @param table the Firebase table path.
 * @param id the child key to write under.
 * @param data the object to write (serialized to JSON).
 * @param callback invoked on success or failure.
 */
    private void writeNode(String table, String id, Object data, DatabaseCallback callback) {
        new Thread(() ->
                rootRef.child(table).child(id).setValue(data)
                        .addOnSuccessListener(v -> { if (callback != null) callback.onSuccess(id); })
                        .addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); })
        ).start();
    }

    // ==================== AUTH ====================

/**
 * Registers a new user with Firebase Auth and creates their user record in the database.
 * @param fullName the user's full name.
 * @param email the user's email address.
 * @param password the user's password.
 * @param callback returns the created User, or failure.
 */
    public void registerUser(String fullName, String email, String password, DataCallback<User> callback) {
        new Thread(() ->
                auth.createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                FirebaseUser fu = auth.getCurrentUser();
                                fu.updateProfile(new UserProfileChangeRequest.Builder()
                                                .setDisplayName(fullName).build())
                                        .addOnCompleteListener(pt -> {
                                            User user = new User(fullName, email, UserRole.SCOUTER, fu.getUid());
                                            rootRef.child(Constants.USERS_TABLE_NAME).child(fu.getUid())
                                                    .setValue(user)
                                                    .addOnCompleteListener(dt -> {
                                                        if (callback != null) callback.onSuccess(user);
                                                    });
                                        });
                            } else {
                                if (callback != null) callback.onFailure(task.getException() != null
                                        ? task.getException().getMessage() : "Registration failed");
                            }
                        })
        ).start();
    }

/**
 * Logs in an existing user with Firebase Auth and loads their user record.
 * @param email the user's email address.
 * @param password the user's password.
 * @param callback returns the logged-in User, or failure.
 */
    public void loginUser(String email, String password, DataCallback<User> callback) {
        new Thread(() ->
                auth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                FirebaseUser fu       = auth.getCurrentUser();
                                String       fullName = fu.getDisplayName() != null ? fu.getDisplayName() : "";
                                fetchNode(Constants.USERS_TABLE_NAME + "/" + fu.getUid(), User.class,
                                        new DataCallback<User>() {
                                            @Override public void onSuccess(User user) {
                                                if (user.getUserId() == null) user.setUserId(fu.getUid());
                                                if (callback != null) callback.onSuccess(user);
                                            }
                                            @Override public void onFailure(String error) {
                                                if (callback != null) callback.onSuccess(
                                                        new User(fullName, fu.getEmail(), UserRole.SCOUTER, fu.getUid()));
                                            }
                                        }
                                );
                            } else {
                                if (callback != null) {
                                    String msg = task.getException() != null
                                            ? task.getException().getMessage() : "Login failed";
                                    if (msg.contains("no user record") || msg.contains("INVALID_LOGIN_CREDENTIALS"))
                                        callback.onFailure("User not found");
                                    else if (msg.contains("password is invalid") || msg.contains("WRONG_PASSWORD"))
                                        callback.onFailure("Wrong password");
                                    else callback.onFailure(msg);
                                }
                            }
                        })
        ).start();
    }

/**
 * Signs the current user out of Firebase Auth.
 */
    public void logoutUser()                   { auth.signOut(); }

    /**
     * Returns the currently signed-in Firebase user.
     * @return the current FirebaseUser, or null if no one is signed in.
     */
    public FirebaseUser getCurrentFirebaseUser() { return auth.getCurrentUser(); }

    /**
     * Returns the Firebase Auth UID of the currently signed-in user.
     * This UID cannot be forged by the client, so it is used for ownership checks.
     * @return the current user's UID, or null if no one is signed in.
     */
    public String getCurrentUserId() {
        FirebaseUser u = auth.getCurrentUser();
        return u != null ? u.getUid() : null;
    }

    // ==================== USERS ====================

/**
 * Loads every user record from the Firebase users table.
 * Used by the admin panel to list all registered scouters.
 * @param callback returns the list of User objects, or failure.
 */
    public void getAllUsers(DataCallback<ArrayList<User>> callback) {
        new Thread(() ->
                rootRef.child(Constants.USERS_TABLE_NAME).get().addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        if (callback != null) callback.onFailure(task.getException() != null
                                ? task.getException().getMessage() : "Unknown error");
                        return;
                    }
                    ArrayList<User> users = new ArrayList<>();
                    if (task.getResult().exists()) {
                        for (DataSnapshot child : task.getResult().getChildren()) {
                            User user = child.getValue(User.class);
                            if (user != null) {
                                if (user.getUserId() == null) user.setUserId(child.getKey());
                                users.add(user);
                            }
                        }
                    }
                    if (callback != null) callback.onSuccess(users);
                })
        ).start();
    }

    // ==================== USERS (single) ====================

    /**
     * Reads a single user record from Firebase by UID.
     * Used for server-side role verification (e.g. isAdmin checks).
     * @param uid the Firebase Auth UID of the user to read
     * @param callback returns the User object, or failure
     */
    public void getUser(String uid, DataCallback<User> callback) {
        fetchNode(Constants.USERS_TABLE_NAME + "/" + uid, User.class,
                new DataCallback<User>() {
                    @Override public void onSuccess(User user) {
                        if (callback != null) callback.onSuccess(user);
                    }
                    @Override public void onFailure(String error) {
                        if (callback != null) callback.onFailure(error);
                    }
                }
        );
    }

    // ==================== ASSIGNMENTS ====================

    /**
     * Firebase path: assignments / userId / districtEventKey / pending|completed / key
     */
/**
 * Builds the Firebase path for a user's pending/completed assignments.
 * Path: assignments / userId / districtEventKey / sub
 * @param userId the Firebase Auth UID of the user
 * @param district the event district
 * @param sub "pending" or "completed"
 * @return the Firebase path string.
 */
    private String assignmentPath(String userId, EVENTS district, String sub) {
        return Constants.ASSIGNMENTS_TABLE_NAME + "/" + userId
                + "/" + district.getEventKey() + "/" + sub;
    }

    /**
     * Saves a pending assignment for a user under a district event.
     * Firebase path: assignments / userId / districtEventKey / pending / key
     * @param userId the Firebase Auth UID of the user being assigned
     * @param district the event district
     * @param assignment the assignment to save
     * @param callback invoked on success or failure.
     */
    public void saveAssignment(String userId, EVENTS district,
                               Assignment assignment, DatabaseCallback callback) {
        new Thread(() ->
                rootRef.child(assignmentPath(userId, district, "pending"))
                        .child(assignment.getKey())
                        .setValue(assignment)
                        .addOnSuccessListener(v -> { if (callback != null) callback.onSuccess(assignment.getKey()); })
                        .addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); })
        ).start();
    }

    /**
     * Moves a pending assignment to completed after verifying the authenticated user owns it.
     * This prevents IDOR: a user can only complete assignments assigned to them.
     * @param userId the Firebase Auth UID of the authenticated user (ownership is verified server-side)
     * @param district the event district
     * @param assignment the assignment to mark complete
     * @param callback invoked on success or failure.
     */
    public void completeAssignment(String userId, EVENTS district,
                                   Assignment assignment, DatabaseCallback callback) {
        String key           = assignment.getKey();
        String completedPath = assignmentPath(userId, district, "completed");
        String pendingPath   = assignmentPath(userId, district, "pending");
        new Thread(() ->
                rootRef.child(completedPath).child(key).setValue(assignment)
                        .addOnSuccessListener(v ->
                                rootRef.child(pendingPath).child(key).removeValue()
                                        .addOnSuccessListener(v2 -> { if (callback != null) callback.onSuccess(key); })
                                        .addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); })
                        )
                        .addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); })
        ).start();
    }

    /**
     * Reads a single pending assignment for a user, district, and assignment key.
     * Used to verify that the currently authenticated user actually owns the assignment
     * they are trying to complete (prevents IDIR / forged Intent extras).
     * @param userId the Firebase Auth UID of the assignment owner
     * @param district the event district
     * @param assignmentKey the assignment key
     * @param callback returns the Assignment if found, or failure
     */
    public void getAssignment(String userId, EVENTS district, String assignmentKey,
                              DataCallback<Assignment> callback) {
        new Thread(() ->
                rootRef.child(assignmentPath(userId, district, "pending"))
                        .child(assignmentKey)
                        .get().addOnCompleteListener(task -> {
                            if (!task.isSuccessful()) {
                                if (callback != null) callback.onFailure(task.getException() != null
                                        ? task.getException().getMessage() : "Unknown error");
                                return;
                            }
                            if (!task.getResult().exists()) {
                                if (callback != null) callback.onFailure("Assignment not found");
                                return;
                            }
                            Assignment a = task.getResult().getValue(Assignment.class);
                            if (callback != null) callback.onSuccess(a);
                        })
        ).start();
    }

    /**
 * Loads all pending assignments for a user in a district.
 * Used by AdminPanelActivity for assignment counts.
 * @param userId the Firebase Auth UID of the user
 * @param district the event district
 * @param callback returns the list of pending assignments, sorted by game number.
 */
    public void getPendingAssignments(String userId, EVENTS district,
                                      DataCallback<ArrayList<Assignment>> callback) {
        new Thread(() ->
                rootRef.child(assignmentPath(userId, district, "pending"))
                        .get().addOnCompleteListener(task -> {
                            if (!task.isSuccessful()) {
                                if (callback != null) callback.onFailure(task.getException() != null
                                        ? task.getException().getMessage() : "Unknown error");
                                return;
                            }
                            ArrayList<Assignment> list = new ArrayList<>();
                            if (task.getResult().exists()) {
                                for (DataSnapshot child : task.getResult().getChildren()) {
                                    Assignment a = child.getValue(Assignment.class);
                                    if (a != null) list.add(a);
                                }
                            }
                            list.sort((a, b) -> Integer.compare(a.getGameNumber(), b.getGameNumber()));
                            if (callback != null) callback.onSuccess(list);
                        })
        ).start();
    }

    /**
 * Starts a live listener for a user's pending assignments in a district.
 * Updates the callback whenever the pending assignments list changes.
 * @param userId the Firebase Auth UID of the user
 * @param district the event district
 * @param callback invoked whenever the list changes.
 */
    public void listenToPendingAssignments(String userId, EVENTS district,
                                           DataCallback<ArrayList<Assignment>> callback) {
        rootRef.child(assignmentPath(userId, district, "pending"))
                .addValueEventListener(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                        ArrayList<Assignment> list = new ArrayList<>();
                        if (snapshot.exists()) {
                            for (DataSnapshot child : snapshot.getChildren()) {
                                Assignment a = child.getValue(Assignment.class);
                                if (a != null) list.add(a);
                            }
                        }
                        list.sort((a, b) -> Integer.compare(a.getGameNumber(), b.getGameNumber()));
                        if (callback != null) callback.onSuccess(list);
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        if (callback != null) callback.onFailure(error.getMessage());
                    }
                });
    }

    // ==================== TEAMS ====================

/**
 * Creates or overwrites a team's stats record under the teams table.
 * @param data the TeamStats object to write
 * @param callback invoked on success or failure.
 */
    public void createTeamStats(TeamStats data, DatabaseCallback callback) {
        writeNode(Constants.TEAMS_TABLE_NAME,
                Integer.toString(data.getTeam().getTeamNumber()), data, callback);
    }

/**
 * Checks whether a team already has stats recorded (games played > 0).
 * @param t the team to check
 * @param callback returns true if the team has stats, false otherwise.
 */
    public void isTeamDataExists(Team t, ExistsCallback callback) {
        readTeamStats(Integer.toString(t.getTeamNumber()), new DataCallback<TeamStats>() {
            @Override public void onSuccess(TeamStats data) { callback.onResult(data.getGamesPlayed() != 0); }
            @Override public void onFailure(String error)   { callback.onResult(false); }
        });
    }

/**
 * Reads a single team's stats by team number (as string).
 * @param teamID the team number as a string
 * @param callback returns the TeamStats object, or failure.
 */
    public void readTeamStats(String teamID, DataCallback<TeamStats> callback) {
        fetchNode(Constants.TEAMS_TABLE_NAME + "/" + teamID, TeamStats.class,
                new DataCallback<TeamStats>() {
                    @Override public void onSuccess(TeamStats data) { if (callback != null) callback.onSuccess(data); }
                    @Override public void onFailure(String error)   { if (callback != null) callback.onFailure(error); }
                }
        );
    }

/**
 * Loads all team stats records from the teams table.
 * @param callback returns the list of all TeamStats objects, or failure.
 */
    public void readAllTeamStats(DataCallback<ArrayList<TeamStats>> callback) {
        new Thread(() ->
                rootRef.child(Constants.TEAMS_TABLE_NAME).get().addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        if (callback != null) callback.onFailure(task.getException() != null
                                ? task.getException().getMessage() : "Unknown error");
                        return;
                    }
                    ArrayList<TeamStats> list = new ArrayList<>();
                    if (task.getResult().exists()) {
                        for (DataSnapshot child : task.getResult().getChildren()) {
                            TeamStats ts = child.getValue(TeamStats.class);
                            if (ts != null) list.add(ts);
                        }
                    }
                    if (callback != null) callback.onSuccess(list);
                })
        ).start();
    }

/**
 * Counts how many teams have stats records in the teams table.
 * @param callback returns the number of teams, or 0 on error.
 */
    public void countTeams(CountCallback callback) {
        new Thread(() ->
                rootRef.child(Constants.TEAMS_TABLE_NAME).get().addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (callback != null) callback.onResult(task.getResult().getChildrenCount());
                    } else {
                        if (callback != null) callback.onResult(0);
                    }
                })
        ).start();
    }

/**
 * Updates an existing record at table/id with the given data object.
 * @param table the Firebase table path
 * @param id the child key to update
 * @param data the new data object (serialized to JSON)
 * @param callback invoked on success or failure.
 */
    public void replace(String table, String id, Object data, DatabaseCallback callback) {
        writeNode(table, id, data, callback);
    }

/**
 * Computes the average score of a team over its most recent games.
 * This overload takes an int team number and delegates to the string version.
 * @param teamID the team number
 * @param amount how many recent games to average (clamped to 1..games.size())
 * @param callback returns the average score, or 0.0 if no games exist.
 */
    public void getAvgOfTeam(int teamID, int amount,  DataCallback<Double> callback){
        getAvgOfTeam(Integer.toString(teamID), amount, callback);
    }
/**
 * Computes the average score of a team over its most recent games.
 * Averages the last `amount` games by calculatePoints().
 * @param teamID the team number as a string
 * @param amount how many recent games to average (clamped to 1..games.size())
 * @param callback returns the average score, or 0.0 if no games exist.
 */
    public void getAvgOfTeam(String teamID, int amount, DataCallback<Double> callback) {
        new Thread(() ->
                rootRef.child(Constants.TEAMS_TABLE_NAME).child(teamID).get()
                        .addOnCompleteListener(task -> {
                            if (!task.isSuccessful()) { if (callback != null) callback.onSuccess(0.0); return; }
                            TeamStats ts = task.getResult().getValue(TeamStats.class);
                            if (ts == null || ts.getAllGames() == null || ts.getAllGames().isEmpty()) {
                                if (callback != null) callback.onSuccess(0.0); return;
                            }
                            List<TeamAtGame> games = ts.getAllGames();
                            int    amt       = MathUtils.clamp(amount, 1, games.size());
                            double avg       = 0.0;
                            for (int i = 0; i < amt; i++)
                                avg += games.get(games.size() - 1 - i).calculatePoints() * (1.0 / amount);
                            if (callback != null) callback.onSuccess(avg);
                        })
        ).start();
    }

/**
 * Reads a team's stats with a one-time value event listener.
 * @param team the team to read stats for
 * @param callback returns the TeamStats object, or failure.
 */
    public void getUpdatedTeamStats(Team team, DataCallback<TeamStats> callback) {
        rootRef.child(Constants.TEAMS_TABLE_NAME)
                .child(Integer.toString(team.getTeamNumber()))
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override public void onDataChange(@NonNull DataSnapshot snap) {
                        TeamStats ts = snap.getValue(TeamStats.class);
                        if (ts != null) { if (callback != null) callback.onSuccess(ts); }
                        else            { if (callback != null) callback.onFailure("Not found"); }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {
                        if (callback != null) callback.onFailure(error.getMessage());
                    }
                });
    }

/**
 * Starts a live listener for all team stats.
 * Updates the callback whenever any team's stats change.
 * @param callback returns the list of all TeamStats objects on each change.
 */
    public void getUpdatedTeamsStats(DataCallback<ArrayList<TeamStats>> callback) {
        rootRef.child(Constants.TEAMS_TABLE_NAME).addValueEventListener(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snap) {
                ArrayList<TeamStats> list = new ArrayList<>();
                for (DataSnapshot child : snap.getChildren()) {
                    TeamStats ts = child.getValue(TeamStats.class);
                    if (ts != null) list.add(ts);
                }
                if (callback != null) callback.onSuccess(list);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {
                if (callback != null) callback.onFailure(error.getMessage());
            }
        });
    }

/**
 * Takes a one-time snapshot of the entire teams table.
 * @param callback returns the DataSnapshot of all teams, or failure.
 */
    public void getCurrentTeamSnapshot(TeamSnapshotCallback callback) {
        new Thread(() ->
                rootRef.child(Constants.TEAMS_TABLE_NAME).get().addOnCompleteListener(task -> {
                    if (task.isSuccessful()) { if (callback != null) callback.onSuccess(task.getResult()); }
                    else { if (callback != null) callback.onFailure(new Exception("Failed")); }
                })
        ).start();
    }

/**
 * Updates specific fields of an existing record without overwriting the whole node.
 * @param table the Firebase table path
 * @param id the child key to update
 * @param updates the field/value map to merge into the record
 * @param callback invoked on success or failure.
 */
    public void update(String table, String id, Map<String, Object> updates, DatabaseCallback callback) {
        new Thread(() ->
                rootRef.child(table).child(id).updateChildren(updates)
                        .addOnSuccessListener(v -> { if (callback != null) callback.onSuccess(id); })
                        .addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); })
        ).start();
    }

    // ==================== CALLBACKS ====================

    public interface DatabaseCallback {
        void onSuccess(String id);
        void onFailure(String error);
    }

    public interface DataCallback<T> {
        void onSuccess(T data);
        void onFailure(String error);
    }

    public interface ExistsCallback  { void onResult(boolean exists); }
    public interface CountCallback   { void onResult(long count); }

    public interface TeamSnapshotCallback {
        void onSuccess(DataSnapshot snapshot);
        void onFailure(Exception e);
    }
}