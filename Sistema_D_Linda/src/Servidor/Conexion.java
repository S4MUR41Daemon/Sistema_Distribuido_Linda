package Servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Pre: ---
 * Post: Clase base para manejar conexiones de red en el servidor.
 */
public class Conexion {
    private final int puerto = 1234;
    private final String host = ""; // dirección del servidor (ajustar según despliegue: localhost para pruebas)

    protected ServerSocket serverSockets; // Socket del servidor
    protected Socket socketCliente; // Socket del cliente

    /**
     * Pre: tipo debe ser "servidor" o "cliente"
     * Post: Crea una conexión de servidor o cliente según el tipo especificado.
     */
    public Conexion(String tipo) throws IOException {
        if (tipo.equalsIgnoreCase("servidor")) {
            serverSockets = new ServerSocket(puerto);
        } else {
            socketCliente = new Socket(host, puerto);
        }
    }
}
