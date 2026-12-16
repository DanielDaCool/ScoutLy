package com.example.mainapp.Utils.TeamUtils;

import com.example.mainapp.Utils.DatabaseUtils.Climb;
import com.example.mainapp.Utils.GamePiece;
import com.google.firebase.database.Exclude;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the TeamAtGame component in the application.
 *
 * This class is responsible for handling the logic, data flow,
 * and interactions related to its specific feature inside the Android app.
 */
public class TeamAtGame implements Serializable {
    private Team team;
    private List<GamePieceScore> gamePiecesScored;
    private int gameID;
    private Map<String, Integer> gamePieceCount;
    private Climb climb;



    public TeamAtGame() {
        this.gamePiecesScored = new ArrayList<>();
        this.gamePieceCount = new HashMap<>();
        this.climb = Climb.DIDNT_TRY;
    }

    public TeamAtGame(Team team, int gameID) {
        this.team = team;
        this.gamePiecesScored = new ArrayList<>();
        this.gameID = gameID;
        this.gamePieceCount = new HashMap<>();
        for (GamePiece g : GamePiece.values()) {
            gamePieceCount.put(g.name(), 0);
        }
        this.climb = Climb.DIDNT_TRY;

    }

/**
 * Returns the team that played in this game.
 */
    public Team getTeam() {
        return this.team;
    }

/**
 * Sets the team that played in this game.
 * @param team the team.
 */
    public void setTeam(Team team) {
        this.team = team;
    }

/**
 * Returns the ID of this game.
 */
    public int getGameID() {
        return this.gameID;
    }


/**
 * Returns the list of game pieces scored in this game.
 */
    public List<GamePieceScore> getGamePiecesScored() {
        return this.gamePiecesScored;
    }


    public Map<String, Integer> getGamePieceCount() {
        return this.gamePieceCount;
    }


/**
 * Sets the climb result for this game.
 * @param c the climb result.
 */
    public void setClimb(Climb c){
        this.climb = c;
    }
/**
 * Returns the climb result for this game.
 */
    public Climb getClimb(){return this.climb;}


/**
 * Records a game piece scored in this game and updates the piece count.
 * @param gamePiece the piece that was scored.
 * @param isScoredInAuto true if scored in auto, false if in teleop.
 */
    public void addGamePieceScored(GamePiece gamePiece, Boolean isScoredInAuto) {
        if (this.gamePiecesScored == null) {
            this.gamePiecesScored = new ArrayList<>();
        }
        if (this.gamePieceCount == null) {
            this.gamePieceCount = new HashMap<>();
        }

        this.gamePiecesScored.add(new GamePieceScore(gamePiece.name(), isScoredInAuto));
        String key = gamePiece.name();
        this.gamePieceCount.put(key, gamePieceCount.getOrDefault(key, 0) + 1);
    }


    public void addGamePieceScored(GamePieceScore gamePieceScore, int count){
        for(int i = 0; i < count; i++) addGamePieceScored(GamePiece.getGamePieceFromString(gamePieceScore.getPiece()), gamePieceScore.isInAuto());
    }


    @Exclude
/**
 * Returns the total points for this game, including climb points.
 */
    public int calculatePoints() {
        if (gamePiecesScored == null || gamePiecesScored.isEmpty()) {
            return 0;
        }

        int sum = 0;
        for (GamePieceScore g : gamePiecesScored) {
            sum+= g.getPoints();
        }
        return sum + climb.getPoints();
    }

    public static class GamePieceScore implements Serializable {
        private String piece;
        private boolean inAuto;

        public GamePieceScore() {
        }

/**
 * Returns the points for this scored game piece, using auto or teleop value.
 */
        public int getPoints(){
            GamePiece piece = GamePiece.valueOf(this.piece);
            return this.inAuto ? piece.getAutoPoints() : piece.getTeleopPoints();


        }
        public GamePieceScore(String piece, boolean inAuto) {
            this.piece = piece;
            this.inAuto = inAuto;
        }
        public  GamePieceScore(GamePiece g, boolean inAuto){
            this(g.name(), inAuto);
        }

/**
 * Returns the name of this scored game piece.
 */
        public String getPiece() {
            return piece;
        }


/**
 * Returns true if this game piece was scored in auto.
 */
        public boolean isInAuto() {
            return inAuto;
        }

    }
}