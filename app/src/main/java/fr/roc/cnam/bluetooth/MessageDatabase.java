package fr.roc.cnam.bluetooth;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class MessageDatabase extends SQLiteOpenHelper {

    private static final String DB="chat.db"; // Nom de la base de données

    private static final int VERSION=1; // Version de la base de données


    public MessageDatabase(Context c){

        super(c,DB,null,VERSION);

    }


    // Création de la table messages dans la base de données DB
    @Override
    public void onCreate(SQLiteDatabase db){

        db.execSQL(

                "CREATE TABLE messages("+

                        "id INTEGER PRIMARY KEY AUTOINCREMENT,"+

                        "message TEXT NOT NULL,"+

                        "sender INTEGER NOT NULL,"+

                        "timestamp LONG NOT NULL)"

        );


    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion){
        db.execSQL("DROP TABLE IF EXISTS messages"); // Suppression de la table messages si elle existe
        onCreate(db); // Création de la table messages
    }

}
