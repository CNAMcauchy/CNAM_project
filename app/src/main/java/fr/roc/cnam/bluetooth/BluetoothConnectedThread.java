package fr.roc.cnam.bluetooth;


import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.*;
import java.nio.charset.StandardCharsets;

public class BluetoothConnectedThread extends Thread {


    private final BluetoothSocket socket; // Socket Bluetooth du thread de connexion Bluetooth avec le serveur ou le client

    private final BufferedReader reader; // Flux de lecture de données Bluetooth

    private final BufferedWriter writer; // Flux d'écriture de données Bluetooth

    private volatile boolean running=true; // Flag pour savoir si le thread est en cours d'exécution ou non et pour gérer l'arrêt propre du thread

    private volatile boolean userClosed = false; // Flag pour savoir si l'utilisateur a fermé la connexion Bluetooth

    private volatile boolean disconnectedNotified=false; // Flag pour savoir si la déconnexion a déjà été notifiée à l'utilisateur

    private volatile OnMessageReceived listener; // Interface pour gérer les messages reçus

    private int writeErrors = 0; // Nombre d'erreurs d'écriture survenus lors de l'envoi de messages



    public BluetoothConnectedThread(BluetoothSocket socket, OnMessageReceived listener) throws IOException {

        this.socket=socket;
        this.listener=listener;
        userClosed=false; // Réinitialisation du flag userClosed à false
        disconnectedNotified=false; // Réinitialisation du flag disconnectedNotified à false

        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }


    // Retourne le socket Bluetooth du thread de connexion Bluetooth
    public BluetoothSocket getSocket(){

        return socket;
    }



    // ---------------- LISTENERS ----------------

    // Interface pour gérer les messages reçus par le thread
    public interface OnMessageReceived{
        void onMessage(String message); // Méthode appelée lorsqu'un message est reçu

        // Gestion de la déconnexion du thread de connexion Bluetooth
        void onDisconnected(); // Méthode appelée lorsqu'une connexion est perdue

        // Gestion de la demande de ré-connexion du thread de connexion Bluetooth
        void onReconnectRequested(); // Méthode appelée lorsqu'une demande de réconnexion est reçue

        void onReconnected(); // Méthode appelée lorsqu'une reconnexion est réussie
    }

    // Définit l'interface pour gérer les messages reçus par le thread
    public synchronized void setListener(OnMessageReceived listener){

        this.listener = listener;
    }

    // ----------------   ----------------
    public synchronized OnMessageReceived getListener(){

        return listener;

    }


    @Override
    public void run() {

        try {

            while(running) {

                String msg = reader.readLine(); // Lecture d'un message reçu

                OnMessageReceived l = listener; // Stockage de la référence de l'interface OnMessageReceived dans une variable locale

                if(msg == null) {
                    break;
                }

                if(l != null){
                    l.onMessage(msg); // Appel de la méthode onMessage de l'interface OnMessageReceived avec le message reçu
                }

                Log.i("BT_THREAD", "Message reçu : " + msg);

            }

        } catch(IOException e) {

            if(running) {

                Log.e("BT_THREAD", "Connexion perdue", e);
            }
        // Gestion des erreurs d'entrée/sortie
        } finally {

            running=false;

            try{

                socket.close(); // Fermeture du socket Bluetooth

            }catch(IOException e){
                Log.e("BT_THREAD","Erreur fermeture socket",e);
            }

            BluetoothSocketManager.clear(socket,this); // Effacement du socket Bluetooth du gestionnaire de sockets Bluetooth

            // Notification de la déconnexion à l'utilisateur si l'utilisateur n'a pas fermé la connexion
            // et que la déconnexion n'a pas déjà été notifiée
            synchronized(this) {
                if (!userClosed && !disconnectedNotified) {

                    OnMessageReceived l = listener; // Stockage de la référence de l'interface OnMessageReceived dans une variable locale

                    disconnectedNotified = true; // Définit le flag disconnectedNotified à true pour indiquer que la déconnexion a déjà été notifiée à l'utilisateur

                    try {

                        if(l != null){

                            // Appel de la méthode onDisconnected de l'interface OnMessageReceived
                            // pour indiquer que la déconnexion a été notifiée à l'utilisateur
                            l.onDisconnected(); // Appel de la méthode onDisconnected de l'interface OnMessageReceived

                            // Appel de la méthode onReconnectRequested de l'interface OnMessageReceived
                            // pour indiquer à l'utilisateur de relancer la connexion
                            l.onReconnectRequested();
                        }

                    } catch (Exception e) {
                        Log.e("BT_THREAD", "Erreur callback", e);
                    }
                }
            }
            Log.i("BT_THREAD","Thread Bluetooth terminé");
        }
    }


    // Retourne le statut d'exécution du thread de connexion Bluetooth
    public boolean isRunning(){

        return running;
    }


    // Envoi d'un message au client
    public synchronized boolean write(String msg){

        if(!running)
            return false; // Retourne false si le thread n'est pas en cours d'exécution

        try{

            writer.write(msg); // Envoi du message au client

            // Ajout d'une nouvelle ligne pour séparer les messages sinon ils seront concaténés dans un seul message
            // et readLine() resterait sur la ligne précédente donc bloquerait le thread
            writer.newLine();

            writer.flush(); // Flushage du flux d'écriture pour envoyer les données au client

            writeErrors = 0; // Réinitialisation du nombre d'erreurs d'écriture si l'envoi du message a réussi

            return true; // Retourne true si l'envoi du message a réussi

        }catch(IOException e){

            writeErrors++; // Incrémente le nombre d'erreurs d'écriture si l'envoi du message a échoué

            Log.e("BT_THREAD","Erreur écriture "+writeErrors, e);

            if(writeErrors >= 3){

                running = false; // Arrêt du thread si le nombre d'erreurs d'écriture est supérieur ou égal à 3
                try {
                    socket.close(); // Fermeture du socket Bluetooth
                } catch(IOException ignored){}
            }
            return false;
        }
    }


    // Arrêt propre du thread
    public void cancel(){

        userClosed = true; // Définit le flag userClosed à true pour indiquer que l'utilisateur a fermé la connexion

        running=false; // Définit le flag running à false pour indiquer que le thread doit être interrompu
        try{
            socket.close();
        }catch(IOException ignored){}

        interrupt();

        Log.i("BT_THREAD","Connexion fermée par l'utilisateur");
    }
}