package Servidor;

import Tupla.Tupla;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.concurrent.Semaphore;

public class Servidor1 {
    // Puerto específico para el Servidor 1 (longitud 1-3)
    private static final int PUERTO = 5001;
    private static final int PUERTO_REPLICA = 6001;
    // Estructura de datos para almacenar las tuplas en memoria
    private static final ArrayList<Tupla> listaTuplas = new ArrayList<>();

    // Mutex para proteger la lista (sección crítica)
    private static final Semaphore mutex = new Semaphore(1);

    // Semáforo para "despertar" búsquedas bloqueantes cuando entra una tupla nueva
    private static final Semaphore hayNovedades = new Semaphore(0);

    /**
     * Pre: ---
     * Post: Inicia el servidor de almacenamiento 1 y gestiona peticiones de tuplas.
     */
    public static void main(String[] args) {
        try (ServerSocket serverSocket = new ServerSocket(PUERTO)) {
            System.out.println("Servidor de Almacenamiento 1 listo (Longitud 1-3) en puerto: " + PUERTO);

            while (true) {
                // El servidor se queda a la escucha de una conexión del ManejadorCliente
                Socket socketLinda = serverSocket.accept();
                new Thread(() -> atenderConexion(socketLinda)).start();
            }
        } catch (IOException e) {
            System.err.println("Error en el Servidor de Almacenamiento 1: " + e.getMessage());
        }
    }

    /**
     * Pre: mensaje contiene "OPERACION, val1, val2..."
     * Post: Ejecuta la lógica de LINDA (PN, RN, ReadN) sobre la lista en memoria.
     */
    private static String procesarPeticion(String mensaje) {
        String[] partes = mensaje.split(",");
        String operacion = partes[0].trim().toUpperCase();

        // Extraemos los valores para reconstruir la Tupla
        String[] valores = new String[partes.length - 1];
        for (int i = 1; i < partes.length; i++) {
            valores[i - 1] = partes[i].trim();
        }

        Tupla tPeticion;
        try {
            tPeticion = new Tupla(valores);
        } catch (Exception e) {
            return "ERROR: Tupla inválida: " + e.getMessage();
        }

        // Validación de longitud para este servidor
        int len = tPeticion.getLongitud();
        if (len < 1 || len > 3) {
            return "ERROR: Este servidor solo acepta tuplas de longitud 1 a 3.";
        }

        switch (operacion) {
            case "PN":
                return postNote(tPeticion, mensaje);
            case "RN":
                return removeNoteBloqueante(tPeticion, mensaje);
            case "READN":
                return readNoteBloqueante(tPeticion);
            default:
                return "ERROR: Operación no reconocida por el almacenamiento.";
        }
    }

    /**
     * Pre: socketLinda es una conexión entrante desde el ServidorLinda (router).
     * Post: Lee la petición, la procesa y devuelve una respuesta al router.
     */
    private static void atenderConexion(Socket socketLinda) {
        try (Socket s = socketLinda;
             DataInputStream in = new DataInputStream(s.getInputStream());
             DataOutputStream out = new DataOutputStream(s.getOutputStream())) {

            String mensaje = in.readUTF();
            System.out.println("Petición recibida (S1): " + mensaje);

            String respuesta = procesarPeticion(mensaje);
            out.writeUTF(respuesta);
            out.flush();

        } catch (IOException e) {
            System.err.println("Error atendiendo conexión en Servidor1: " + e.getMessage());
        }
    }

    /**
     * Pre: t es una tupla de longitud 1-3.
     * Post: Inserta la tupla en memoria, intenta replicarla y despierta a posibles hilos bloqueados.
     */
    private static String postNote(Tupla t, String mensajeOriginal) {
        try {
            mutex.acquire();
            try {
                listaTuplas.add(t);
            } finally {
                mutex.release();
            }

            // Replicación "best effort": si la réplica no está levantada, el primario sigue funcionando
            replicarSiSePuede(mensajeOriginal);

            hayNovedades.release();
            return "OK: Tupla almacenada correctamente en Servidor 1.";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "ERROR: Interrupción en PN (Servidor1).";
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 1-3.
     * Post: Espera hasta encontrar una tupla que encaje con el patrón y la devuelve SIN eliminarla.
     */
    private static String readNoteBloqueante(Tupla patron) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (Tupla tAlmacenada : listaTuplas) {
                        if (patron.encajaCon(tAlmacenada)) {
                            return "READN_OK: Tupla encontrada: " + tAlmacenada.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                // No hay coincidencia: bloqueamos hasta que llegue alguna tupla nueva
                hayNovedades.acquire();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR: Interrupción en ReadN (Servidor1).";
            }
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 1-3.
     * Post: Espera hasta encontrar una tupla que encaje con el patrón, la devuelve y la ELIMINA.
     * Además, intenta replicar el borrado (best effort).
     */
    private static String removeNoteBloqueante(Tupla patron, String mensajeOriginal) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (int i = 0; i < listaTuplas.size(); i++) {
                        Tupla tAlmacenada = listaTuplas.get(i);
                        if (patron.encajaCon(tAlmacenada)) {
                            listaTuplas.remove(i);

                            // Replicamos el RN para mantener la copia alineada
                            replicarSiSePuede(mensajeOriginal);

                            return "RN_OK: Tupla eliminada: " + tAlmacenada.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                // No hay coincidencia: bloqueamos hasta que llegue alguna tupla nueva
                hayNovedades.acquire();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR: Interrupción en RN (Servidor1).";
            }
        }
    }

    /**
     * Pre: mensajeOriginal es una petición LINDA (PN o RN) válida para el Servidor1.
     * Post: Intenta enviar la misma petición a la réplica. Si falla, no rompe el flujo del primario.
     */
    private static void replicarSiSePuede(String mensajeOriginal) {
        final String host = "127.0.0.1";
        try (Socket s = new Socket(host, PUERTO_REPLICA);
             DataOutputStream out = new DataOutputStream(s.getOutputStream());
             DataInputStream in = new DataInputStream(s.getInputStream())) {

            out.writeUTF(mensajeOriginal);
            out.flush();
            // Leemos el ACK (aunque no lo usemos, así cerramos limpio)
            in.readUTF();

        } catch (IOException ignored) {
            // Ignorado a propósito: la réplica es un extra, el primario no debe caerse por esto
        }
    }
}