package com.example.mainapp.Utils.DatabaseUtils;

import com.example.mainapp.Utils.Game;
import com.example.mainapp.Utils.TeamUtils.Team;
import com.example.mainapp.Utils.TeamUtils.TeamStats;

import java.util.ArrayList;

/**
 * AppCache holds all scouting data in memory while the app is running.
 *
 * It is a singleton: there is only one cache shared across the whole app.
 * The cache stores team stats, the list of games, Israeli teams, the teams
 * competing at the current event, and counters for total teams and games.
 *
 * Call {@link #clear()} on logout so a new user on the same device does not
 * see the previous user's cached teams, games, or stats.
 */
public class AppCache {
    private static AppCache instance;


    private ArrayList<TeamStats> allTeamStats;
    private ArrayList<Game> gamesList;
    private ArrayList<Team> israeliTeams;
    private long teamCount;
    private int totalGames;
    private Team[] teamsAtEvent;
    private  AppCache(){}

    /**
     * Returns the cached list of all team statistics.
     * @return the list of team stats, or null if not loaded yet.
     */
    public ArrayList<TeamStats> getAllTeamStats() { return allTeamStats; }

    /**
     * Stores the list of all team statistics in the cache.
     * @param allTeamStats the team stats to cache.
     */
    public void setAllTeamStats(ArrayList<TeamStats> allTeamStats) { this.allTeamStats = allTeamStats; }

    /**
     * Returns the cached list of games.
     * @return the list of games, or null if not loaded yet.
     */
    public ArrayList<Game> getGamesList() { return gamesList; }

    /**
     * Stores the list of games in the cache.
     * @param gamesList the games to cache.
     */
    public void setGamesList(ArrayList<Game> gamesList) { this.gamesList = gamesList; }

    /**
     * Returns the cached list of Israeli teams.
     * @return the list of teams, or null if not loaded yet.
     */
    public ArrayList<Team> getIsraeliTeams() { return israeliTeams; }

    /**
     * Stores the list of Israeli teams in the cache.
     * @param israeliTeams the teams to cache.
     */
    public void setIsraeliTeams(ArrayList<Team> israeliTeams) { this.israeliTeams = israeliTeams; }

    /**
     * Returns the total number of teams.
     * @return the team count.
     */
    public long getTeamCount() { return teamCount; }

    /**
     * Sets the total number of teams.
     * @param teamCount the team count to store.
     */
    public void setTeamCount(long teamCount) { this.teamCount = teamCount; }

    /**
     * Returns the number of games played so far.
     * @return the total games count.
     */
    public int getTotalGames() { return totalGames; }

    /**
     * Sets the total number of games played.
     * @param totalGames the total games count to store.
     */
    public void setTotalGames(int totalGames) { this.totalGames = totalGames; }

    /**
     * Returns the array of teams competing at the current event.
     * @return the teams at the event, or null if not loaded yet.
     */
    public Team[] getTeamsAtEvent(){
        return this.teamsAtEvent;
    }

    /**
     * Stores the teams competing at the current event.
     * @param teamsAtEvent the teams to cache.
     */
    public void setTeamsAtEvent(Team[] teamsAtEvent){
        this.teamsAtEvent = teamsAtEvent;
    }


    /**
     * Returns the shared AppCache instance (singleton).
     * @return the single AppCache instance.
     */
    public static synchronized AppCache getInstance(){
        if(instance == null) instance = new AppCache();
        return instance;
    }

    /**
     * Clears all cached in-memory data. Called on logout so a new user on the
     * same device does not see the previous user's teams, games, or stats.
     */
    public void clear() {
        allTeamStats = null;
        gamesList = null;
        israeliTeams = null;
        teamCount = 0;
        totalGames = 0;
        teamsAtEvent = null;
    }
}
