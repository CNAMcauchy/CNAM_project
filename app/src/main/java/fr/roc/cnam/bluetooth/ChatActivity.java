package fr.roc.cnam.bluetooth;



import android.annotation.SuppressLint;
import android.bluetooth.BluetoothSocket;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.IOException;
import java.util.ArrayList;



public class ChatActivity extends AppCompatActivity {

    private static final String TAG="CHAT"; // Tag pour les logs

    private String role; // Role du device (client ou serveur)

    private RecyclerView recyclerView;

    private EditText editMessage;

    private Button btnSend, btnDeconnexion;

    private MessageAdapter adapter; // Adaptateur pour afficher les messages dans le RecyclerView

    private ArrayList<MessageModel> messages = new ArrayList<>(); // Liste des messages à afficher

    private MessageRepository repository; // Repository pour accéder à la base de données SQLite

    private BluetoothSocket socket; // Socket Bluetooth utilisée pour la connexion

    private BluetoothConnectedThread connectedThread; // Thread de connexion Bluetooth

    private BluetoothConnectedThread.OnMessageReceived messageListener; // Interface pour gérer les messages reçus par le thread de connexion Bluetooth



    @SuppressLint("MissingPermission")
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        BluetoothSocketManager.setChatOpened(true); // Définition de l'état du chat à true


        // Récupération du role du device (client ou serveur)
        role = getIntent().getStringExtra(MainActivity.ROLE_EXTRA);


        if(role != null){

            if(MainActivity.ROLE_CLIENT.equals(role)){

                BluetoothSocketManager.setRole(BluetoothSocketManager.CLIENT);

            }else if(MainActivity.ROLE_SERVER.equals(role)){

                BluetoothSocketManager.setRole(BluetoothSocketManager.SERVER);
            }
        }


        recyclerView = findViewById(R.id.recyclerView);
        editMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnDeconnexion = findViewById(R.id.btnDeconnexion);
        adapter = new MessageAdapter(messages); // Création de l'adaptateur avec la liste des messages

        repository = new MessageRepository(this); // Création du repository pour accéder à la base de données SQLite

        messages.addAll(repository.getAll()); // Récupération des messages de la base de données et ajout à la liste des messages


        recyclerView.setAdapter(adapter); // Association de l'adaptateur au RecyclerView
        adapter.notifyDataSetChanged();
        LinearLayoutManager manager = new LinearLayoutManager(this); // Création d'un gestionnaire de layout pour le RecyclerView
        recyclerView.setLayoutManager(manager); // Association du gestionnaire de layout au RecyclerView


        /*
          Détermination du rôle :
            - Si l'adresse Bluetooth est passée → on est client
            - Sinon → on est serveur
        */

        //Récupération du socket depuis le gestionnaire de sockets
        socket = BluetoothSocketManager.getSocket();

        if(socket == null){

            Toast.makeText(this, "Socket Bluetooth absent", Toast.LENGTH_LONG).show();
            finish(); // Fermeture de l'activité si le socket est absente
            return; // Sortie de la méthode si le socket est absente
        }

        // Création du thread de connexion Bluetooth pour recevoir les messages du serveur ou du client
        try {

            // Récupération du thread de connexion Bluetooth depuis le gestionnaire de sockets

            messageListener = createListener(); // Création de l'interface OnMessageReceived pour le thread de connexion Bluetooth

            connectedThread = BluetoothSocketManager.getConnectedThread();

            if(connectedThread != null){

                refreshConnectedThread();

            }else {

                connectedThread = new BluetoothConnectedThread(socket, messageListener); // Création du thread de connexion Bluetooth

                connectedThread.start();

                BluetoothSocketManager.setConnectedThread(connectedThread); // Stockage du thread de connexion Bluetooth dans le gestionnaire de sockets

                runOnUiThread(() -> {
                    btnSend.setEnabled(true);
                    editMessage.setEnabled(true);
                });
            }

        }catch(IOException e){
            Log.e(TAG,"Erreur thread",e);
        }


        // Gestion du clic sur le bouton d'envoi de message
        btnSend.setOnClickListener(v -> {
            String text = editMessage.getText().toString().trim(); // Récupération du texte saisi dans l'EditText

            if(text.trim().isEmpty())
                return;

            // Envoi du message
            sendMessage(text);

            editMessage.setText(""); // Effacement du texte saisi dans l'EditText

        });

        // Gestion du clic sur le bouton de déconnexion
        btnDeconnexion.setOnClickListener(v -> {

            BluetoothSocketManager.clearChat(); // Effacement du chat

            finish();
        });

    }


    // Création de l'interface OnMessageReceived pour le thread de connexion Bluetooth
    private BluetoothConnectedThread.OnMessageReceived createListener(){

        return new BluetoothConnectedThread.OnMessageReceived() {

            // Gestion des messages reçus par le thread de connexion Bluetooth
            @Override
            public void onMessage(String message) {

                runOnUiThread(() ->
                    addReceivedMessage(message)); // Ajout du message reçu dans la liste des messages et mise à jour de l'adaptateur
            }

            // Gestion de la déconnexion du thread de connexion Bluetooth
            @Override
            public void onDisconnected() {

                runOnUiThread(() -> {
                    Toast.makeText(ChatActivity.this, "Connexion Bluetooth perdue", Toast.LENGTH_SHORT).show();

                    disableChat(); // Désactivation du chat si la déconnexion a été notifiée à l'utilisateur
                });
            }


            // Gestion de la demande de reconnexion du thread de connexion Bluetooth
            @Override
            public void onReconnectRequested(){

                runOnUiThread(() ->
                    Toast.makeText(ChatActivity.this, "Tentative de reconnexion...", Toast.LENGTH_SHORT).show());

                BluetoothSocketManager.scheduleReconnect(messageListener); // Demande de reconnexion du thread de connexion Bluetooth

            }

            @Override
            public void onReconnected(){

                runOnUiThread(() -> {
                    refreshConnectedThread(); // Rafraîchissement du thread de connexion Bluetooth
                });
            }
        };
    }



    // Envoi d'un message au correspondant Bluetooth et ajout du message dans la liste des messages
    private void sendMessage(String message){

        if(connectedThread == null || !connectedThread.isRunning()){

            Toast.makeText(this, "Connexion Bluetooth inactive", Toast.LENGTH_SHORT).show();

            disableChat(); // Désactivation du chat si le thread de connexion Bluetooth n'est pas en cours d'exécution

            return; // Sortie de la méthode si le thread de connexion Bluetooth n'est pas en cours d'exécution
        }


        // Envoi du message au correspondant Bluetooth et ajout du message dans la liste des messages si l'envoi a réussi
        if(connectedThread.write(message)){

            addMessage(message); // Ajout du message dans la liste des messages et mise à jour de l'adaptateur

        }else{

            Toast.makeText(this, "Erreur d'envoi", Toast.LENGTH_SHORT).show();

            disableChat(); // Désactivation du chat si l'envoi du message a échoué
        }
    }


    // Ajout d'un message dans la liste des messages et mise à jour de l'adaptateur
    private void addMessage(String text){

        MessageModel m= new MessageModel(text,true); // Création d'un objet MessageModel avec le message et le sender du message

        messages.add(m); // Ajout du message dans la liste des messages

        repository.insert(m); // Insertion du message dans la base de données SQLite

        adapter.notifyItemInserted(messages.size()-1); // Mise à jour de l'adaptateur pour afficher le message ajouté

        recyclerView.scrollToPosition(messages.size()-1); // Défilement du RecyclerView pour afficher le message ajouté

    }

    // Ajout d'un message reçu dans la liste des messages et mise à jour de l'adaptateur
    private void addReceivedMessage(String text){

        MessageModel m = new MessageModel(text,false); // Création d'un objet MessageModel avec le message et le sender du message

        messages.add(m);

        repository.insert(m);

        adapter.notifyItemInserted(messages.size()-1);

        recyclerView.scrollToPosition(messages.size()-1);
    }


    // Désactivation du chat et de l'EditText et du bouton d'envoi de message
    private void disableChat(){

        btnSend.setEnabled(false);

        editMessage.setEnabled(false);

        editMessage.setText("");

    }

    private void refreshConnectedThread(){

        connectedThread = BluetoothSocketManager.getConnectedThread();

        if(connectedThread != null){

            connectedThread.setListener(messageListener); // Mise à jour de l'interface OnMessageReceived du thread de connexion Bluetooth

            btnSend.setEnabled(true);
            editMessage.setEnabled(true);

            editMessage.requestFocus(); // Focus sur l'EditText pour permettre l'envoi de messages

            Toast.makeText(this, "Connexion restaurée", Toast.LENGTH_SHORT).show();
        }
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();

        BluetoothSocketManager.setChatOpened(false); // Réinitialisation de l'état du chat dans l'activité MainActivity
    }
}
