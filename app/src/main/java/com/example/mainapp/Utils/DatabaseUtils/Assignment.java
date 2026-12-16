package com.example.mainapp.Utils.DatabaseUtils;

/**
 * Represents the Assignment component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class Assignment {
    private int gameNumber;
    private int teamNumber;
    private String key; // format: "gameNumber-teamNumber"  "5-5635"

    public Assignment() {}

    public Assignment(int gameNumber, int teamNumber) {
        this.gameNumber = gameNumber;
        this.teamNumber = teamNumber;
        this.key = gameNumber + "-" + teamNumber;
    }

/**
 * Returns the game number.
 */
    public int getGameNumber()  { return gameNumber; }
/**
 * Returns the team number.
 */
    public int getTeamNumber()  { return teamNumber; }
/**
 * Returns the assignment key in gameNumber-teamNumber format.
 */
    public String getKey()      { return key; }


/**
 * Sets the team number and updates the assignment key.
 * @param teamNumber the new team number.
 */
    public void setTeamNumber(int teamNumber) {
        this.teamNumber = teamNumber;
        this.key = gameNumber + "-" + teamNumber;
    }

}