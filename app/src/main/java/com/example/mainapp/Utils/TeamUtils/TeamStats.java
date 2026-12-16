package com.example.mainapp.Utils.TeamUtils;

import com.example.mainapp.Utils.DatabaseUtils.Climb;
import com.example.mainapp.Utils.GamePiece;
import com.google.firebase.database.IgnoreExtraProperties;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
@IgnoreExtraProperties
/**
 * Represents the TeamStats component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class TeamStats implements Serializable {

    private ArrayList<TeamAtGame> allGames;
    private Team team;

    public TeamStats() {
        this.allGames = new ArrayList<>();
    }

    public TeamStats(Team t) {
        this.team = t;
        this.allGames = new ArrayList<>();
    }

/**
 * Returns the team this stat block belongs to.
 */
    public Team getTeam() {
        return this.team;
    }

/**
 * Sets the team this stat block belongs to.
 * @param t the team.
 */
    public void setTeam(Team t) {
        this.team = t;
    }

/**
 * Returns the list of games this team played.
 */
    public List<TeamAtGame> getAllGames() {
        return this.allGames;
    }


/**
 * Adds a played game to this team's list.
 * @param g the game to add.
 */
    public void addGame(TeamAtGame g) {
        allGames.add(g);
    }

/**
 * Returns the average number of successful climbs per game.
 */
    public double calculateAvgClimbPerGame(){
        if (allGames == null || allGames.isEmpty()) {
            return 0.0;
        }

        int count = 0;
        for (TeamAtGame t : allGames){
            if(t.getClimb() != null && t.getClimb() != Climb.DIDNT_TRY && t.getClimb() != Climb.FAILED) count++;
        }
        return  (double) count / allGames.size();
    }
/**
 * Returns the average points scored per game.
 */
    public double calculateAvgPoints() {
        if (allGames == null || allGames.isEmpty()) {
            return 0.0;
        }
        int total = 0;
        for (TeamAtGame t : allGames) {
            total += t.calculatePoints();
        }
        return (double) total / getGamesPlayed();
    }

/**
 * Returns the number of games this team played.
 */
    public int getGamesPlayed() {
        return allGames == null ? 0 : allGames.size();
    }

/**
 * Returns the game piece this team scored most often.
 */
    public GamePiece getMostScoredGamePiece() {
        if (allGames == null || allGames.isEmpty()) {
            return null;
        }
        return TeamUtils.getMostScoredGamePiece(allGames);
    }


/**
 * Returns the average number of game pieces scored per game.
 */
    public double getAvgGamePieceCount() {
        if (allGames == null || allGames.isEmpty()) {
            return 0.0;
        }
        return TeamUtils.getAvgGamePieceCountPerGame(allGames);
    }
}