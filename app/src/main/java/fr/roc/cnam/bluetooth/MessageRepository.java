package fr.roc.cnam.bluetooth;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;

public class MessageRepository {

    private MessageDatabase helper; // Base de données SQLite pour stocker les messages


    public MessageRepository(Context c){
        helper=new MessageDatabase(c);
    }

    // Insertion d'un message dans la base de données
    public void insert(MessageModel m){

        SQLiteDatabase db= helper.getWritableDatabase(); // Récupération de la base de données DB en mode écriture

        ContentValues values= new ContentValues(); // Création d'un objet ContentValues pour stocker les valeurs à insérer dans la base de données

        values.put("message", m.getMessage()); // Stockage du message dans la base de données

        values.put("sender", m.isMine() ? 1:0); // Stockage de l'identifiant du sender dans la base de données

        values.put("timestamp", m.getTimestamp()); // Stockage de l'horodatage du message dans la base de données


        // Insertion des valeurs dans la table messages de la base de données
        db.insert("messages", null, values);
    }


    // Récupération de tous les messages de la base de données
    public ArrayList<MessageModel> getAll(){

        ArrayList<MessageModel> list= new ArrayList<>(); // Liste des messages à retourner

        SQLiteDatabase db= helper.getReadableDatabase(); // Récupération de la base de données DB en mode lecture


        // Requête SQL pour récupérer tous les messages de la table messages de la base de données triés par date
        Cursor c=db.rawQuery("SELECT * FROM messages ORDER BY timestamp", null);

        // Parcours de tous les résultats de la requête SQL
        while(c.moveToNext()){

            // Création d'un objet MessageModel à partir des valeurs du curseur
            // si le sender est 1 alors le message est envoyé par l'utilisateur sinon il est reçu
            MessageModel m =
                    new MessageModel(c.getInt(0), c.getString(1), c.getInt(2)==1, c.getLong(3));

            list.add(m); // Ajout du message à la liste des messages à retourner
        }

        c.close(); // Fermeture du curseur

        return list;


    }










}
