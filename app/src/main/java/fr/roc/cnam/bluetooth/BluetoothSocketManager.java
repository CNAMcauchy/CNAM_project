package fr.roc.cnam.bluetooth;


import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;


public final class BluetoothSocketManager {


    public static final String CLIENT = "CLIENT";

    public static final String SERVER = "SERVEUR";

    private static String role; // Role du device (client ou serveur)
    private static BluetoothSocket socket; // Socket Bluetooth

    private static BluetoothConnectedThread connectedThread; // Thread de connexion Bluetooth

    private static BluetoothClientThread clientThread; // Thread de client Bluetooth

    private static BluetoothServerThread serverThread; // Thread de serveur Bluetooth

    private static String remoteAddress; // Adresse Bluetooth du device distant

    private static boolean chatOpened = false;// Flag pour savoir si le chat est ouvert

    private static boolean reconnecting=false; // Flag pour savoir si la reconnexion est en cours

    private static boolean reconnectScheduled = false; // Flag pour savoir si la réconnexion a été programmée

    private static final Handler reconnectHandler = new Handler(Looper.getMainLooper()); // Gestionnaire d'évènements pour la réconnexion

    private static final Handler mainHandler = new Handler(Looper.getMainLooper()); // Gestionnaire d'évènements pour le thread principal



    private static Runnable reconnectRunnable; // Runnable pour la réconnexion

    private static ServerConnectionListener serverConnectionListener;

    private static Context context; // Context de l'application

    private BluetoothSocketManager(){}



    // ---------------- CONTEXT ----------------

    public static synchronized void init(Context c){

        context=c.getApplicationContext();
    }


// ---------------- CHAT ----------------

    public static synchronized boolean isChatOpened(){
        return chatOpened;
    }

    public static synchronized void setChatOpened(boolean value){
        chatOpened=value;
    }



    // Retourne le socket Bluetooth
    public static synchronized BluetoothSocket getSocket(){
        return socket;
    }


    // ---------------- CONNEXION THREAD ----------------

    // Gestion des threads de connexion Bluetooth
    public static synchronized void setConnectedThread(
            BluetoothConnectedThread thread){

        connectedThread = thread;
    }

    // Retourne le thread de connexion Bluetooth
    public static synchronized BluetoothConnectedThread getConnectedThread(){

        return connectedThread;
    }


    // ---------------- CLIENT THREAD ----------------

    public static synchronized void setClientThread(BluetoothClientThread thread) {

        clientThread = thread; // Stockage du thread de client Bluetooth dans le gestionnaire de sockets
    }

    public static synchronized BluetoothClientThread getClientThread() {

        return clientThread; // Retourne le thread de client Bluetooth depuis le gestionnaire de sockets
    }




// ---------------- SERVER THREAD ----------------

    public static synchronized void setServerThread(
            BluetoothServerThread thread){

        serverThread = thread;
    }


    public static synchronized BluetoothServerThread getServerThread(){

        return serverThread;
    }


    // ---------------- ROLE ----------------

    // Stocke le role du device (client ou serveur)
    public static synchronized void setRole(String r){
        role = r;
    }



    // ---------------- SERVER CALLBACK ----------------

    public interface ServerConnectionListener{
        void onNewServerSocket(BluetoothSocket socket);
    }

    public static synchronized void setServerConnectionListener(
            ServerConnectionListener listener){

        serverConnectionListener = listener;
    }

    public static synchronized void notifyServerSocket(
            BluetoothSocket socket){

        if(serverConnectionListener != null){

            serverConnectionListener.onNewServerSocket(socket);
        }
    }


    // ---------------- REPLACE CONNECTION ----------------

    public static synchronized void replaceConnection(BluetoothSocket newSocket, String newRole, BluetoothConnectedThread.OnMessageReceived listener) {



        if (connectedThread != null) {
            connectedThread.setListener(null); // Réinitialisation du listener du thread de connexion Bluetooth
            connectedThread.cancel(); // Arrêt du thread de connexion Bluetooth
            connectedThread = null; // Réinitialisation du thread de connexion Bluetooth à null
        }

        if(socket != null){
            try{
                socket.close(); // Fermeture du socket Bluetooth
            }catch(IOException ignored){}
        }

        socket = newSocket;
        role = newRole;

        remoteAddress = newSocket.getRemoteDevice().getAddress(); // Stockage de l'adresse MAC du device distant

        chatOpened = true; // Définit le flag chatOpened à true pour indiquer que le chat est ouvert

        try {

            BluetoothConnectedThread thread = new BluetoothConnectedThread(newSocket, listener);

            setConnectedThread(thread); // Stockage du nouveau thread de connexion Bluetooth dans le gestionnaire de sockets


            thread.start();

            mainHandler.post(() -> {

                if(listener != null){

                    listener.onReconnected(); // Appel de la méthode onReconnected du listener du thread de connexion Bluetooth
                }
            });

        } catch (IOException e) {

            Log.e("BT_MANAGER","Erreur replaceConnection",e);

            socket = null;
            connectedThread = null;
            chatOpened = false;
        }

    }



    // ---------------- RECONNECT ----------------

    public static synchronized void reconnect(BluetoothConnectedThread.OnMessageReceived listener) {

        if (reconnecting) {
            Log.i("BT_MANAGER", "Reconnexion déjà en cours");
            return;
        }

        reconnecting = true;

        try {

            if (remoteAddress == null) {
                Log.e("BT_MANAGER", "Adresse distante absente");
                reconnecting=false; // Réinitialisation du flag reconnecting à false pour indiquer que la reconnexion n'est pas en cours
                return;
            }

            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();

            if (adapter == null) {
                Log.e("BT_MANAGER", "Bluetooth indisponible");
                reconnecting=false;
                return;
            }

            BluetoothDevice device = adapter.getRemoteDevice(remoteAddress);

            if (CLIENT.equals(role)) {

                final BluetoothClientThread[] clientWrapper = new BluetoothClientThread[1];

                clientWrapper[0] = new BluetoothClientThread(device, new BluetoothClientThread.ConnectionListener() {

                    @Override
                    public void onConnected(BluetoothSocket socket) {

                        try {

                            // Appel de la méthode replaceConnection pour remplacer la connexion existante par la nouvelle connexion avec le listener
                            BluetoothSocketManager.replaceConnection(socket, CLIENT, listener);

                        } finally {

                            synchronized (BluetoothSocketManager.class) {

                                if (clientThread == clientWrapper[0]) {
                                    clientThread = null;
                                }

                                reconnecting = false;
                            }
                        }
                    }


                    @Override
                    public void onFailed() {

                        synchronized (BluetoothSocketManager.class) {

                            if (clientThread == clientWrapper[0]) {
                                clientThread = null;
                            }

                            reconnecting = false;
                        }

                        Log.e("BT_MANAGER","Reconnexion échouée");
                    }
                });

                setClientThread(clientWrapper[0]);

                clientWrapper[0].start();

                return;
            }

            if (SERVER.equals(role)) {

                BluetoothServerThread existing = getServerThread(); // Récupération du thread de serveur Bluetooth existant

                if (existing != null && existing.isAlive()) {

                    Log.i("BT_MANAGER", "Serveur actif : attente connexion");

                    reconnecting = false; // Réinitialisation du flag reconnecting à false pour indiquer que la reconnexion n'est pas en cours
                    return;
                }

                reconnecting = false;
            }

        } catch (Exception e) {

            reconnecting = false;

            Log.e("BT_MANAGER", "Erreur reconnexion", e);
        }
    }



    // ---------------- HANDLER ----------------

    public static synchronized void scheduleReconnect(
            BluetoothConnectedThread.OnMessageReceived listener) {

        if (reconnecting || reconnectScheduled)
            return;

        reconnectScheduled = true; // Définit le flag reconnectScheduled à true pour indiquer qu'une seule réconnexion a été programmée

        reconnectRunnable = () -> {synchronized (BluetoothSocketManager.class) {

                reconnectScheduled = false; // Réinitialisation du flag reconnectScheduled à false pour indiquer que la réconnexion n'a pas été programmée

            }

            reconnect(listener); // Appel de la méthode reconnect pour relancer la connexion

        };

        reconnectHandler.postDelayed(reconnectRunnable,3000); // Programmation de la réconnexion dans 3 secondes
    }


    // ---------------- NETTOYAGE ----------------

    // Efface le socket Bluetooth et le thread de connexion Bluetooth
    public static synchronized void clear(BluetoothSocket s, BluetoothConnectedThread thread){

        if(socket == s){
            socket = null;
        }

        if(connectedThread == thread){
            connectedThread=null;
        }

        if(socket == null && connectedThread == null){
            chatOpened=false;
        }


    }


    // ---------------- NETTOYAGE CHAT UNIQUEMENT ----------------

    public static synchronized void clearChat() {
        if(socket != null){
            try{
                socket.close();
            }catch(IOException ignored){}
            socket = null;
        }


        if (connectedThread != null) {
            connectedThread.cancel(); // Arrêt du thread de connexion Bluetooth
            connectedThread = null; // Réinitialisation du thread de connexion Bluetooth à null
        }

        if(clientThread != null){

            clientThread.cancel(); // Arrêt du thread de client Bluetooth
            clientThread = null; // Réinitialisation du thread de client Bluetooth à null

        }

        remoteAddress = null; // Réinitialisation de l'adresse MAC du device distant à null
        role = null; // Réinitialisation du role du device à null

        reconnecting = false; // Réinitialisation du flag reconnecting à false pour indiquer que la reconnexion n'est pas en cours
        reconnectScheduled = false; // Réinitialisation du flag reconnectScheduled à false pour indiquer que la réconnexion n'a pas été programmée

        if(reconnectRunnable != null){

            reconnectHandler.removeCallbacks(reconnectRunnable); // Annulation de la réconnexion

            reconnectRunnable = null; // Réinitialisation du runnable de réconnexion à null
        }

        chatOpened = false; // Définit le flag chatOpened à false pour indiquer que le chat n'est pas ouvert



    }



// ---------------- NETTOYAGE BLUETOOTH COMPLET ----------------

    public static synchronized void clearBluetooth(){


        clearChat();


        if(serverThread != null){

            serverThread.cancel();
            serverThread = null;

        }


        Log.i("BT_MANAGER","Bluetooth complètement nettoyé");

    }
}