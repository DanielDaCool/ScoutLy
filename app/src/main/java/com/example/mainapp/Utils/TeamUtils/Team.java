package com.example.mainapp.Utils.TeamUtils;

import java.io.Serializable;

/**
 * Represents the Team component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class Team implements Serializable {
    public static Team kDefaultTeam = new Team(-1, "Error");
    private int teamNumber;
    private String teamName;

    public Team(){}
    public Team(int teamNumber, String teamName) {
        this.teamNumber = teamNumber;
        this.teamName = teamName;
    }

/**
 * Returns the team number.
 */
    public int getTeamNumber() {
        return teamNumber;
    }

/**
 * Sets the team number.
 * @param teamNumber the new team number.
 */
    public void setTeamNumber(int teamNumber) {
        this.teamNumber = teamNumber;
    }

/**
 * Returns the team name.
 */
    public String getTeamName() {
        return teamName;
    }

}