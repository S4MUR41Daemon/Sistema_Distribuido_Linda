package Servidor;

/**
 * Pre: ---
 * Post: Servidor réplica del Servidor1 (tuplas 1-3). Mantiene una copia en memoria.
 * Puede recibir replicación (desde el primario) y también servir como failover si el primario cae.
 */
public class ReplicaServidor1 {
    // Puerto específico para la Réplica del Servidor 1
    private static final int PUERTO = 6001;

    // La réplica comparte la misma lógica de almacenamiento que el Servidor1,
    // pero NO hace a su vez replicación (para no crear bucles).

    /**
     * Pre: ---
     * Post: Inicia el servidor réplica del Servidor 1. Recibe operaciones PN y RN desde el primario,
     * y también puede atender peticiones del router si el primario cae (failover).
     */
    public static void main(String[] args) {
        // Para simplificar (nivel DAM): reutilizamos exactamente la clase Servidor1 como referencia mental,
        // pero mantenemos una implementación propia y ligera.
        ReplicaStorageLoop.startReplica(PUERTO);
    }
}

/**
 * Pre: ---
 * Post: Implementa la lógica interna de la réplica: almacenamiento en memoria, operaciones PN/RN/ReadN
 * y semántica bloqueante usando semáforos.
 */
class ReplicaStorageLoop {
    private static final java.util.ArrayList<Tupla.Tupla> listaTuplas = new java.util.ArrayList<>();
    private static final java.util.concurrent.Semaphore mutex = new java.util.concurrent.Semaphore(1);
    private static final java.util.concurrent.Semaphore hayNovedades = new java.util.concurrent.Semaphore(0);

    /**
     * Pre: puerto es un puerto libre donde escuchar (por defecto 6001).
     * Post: Arranca el bucle de aceptación de conexiones de la réplica.
     */
    public static void startReplica(int puerto) {
        try (java.net.ServerSocket serverSocket = new java.net.ServerSocket(puerto)) {
            System.out.println("Réplica Servidor1 lista (Longitud 1-3) en puerto: " + puerto);

            while (true) {
                java.net.Socket socket = serverSocket.accept();
                new Thread(() -> atender(socket)).start();
            }
        } catch (java.io.IOException e) {
            System.err.println("Error en la Réplica Servidor1: " + e.getMessage());
        }
    }

    /**
     * Pre: socket es una conexión entrante.
     * Post: Procesa una única petición y devuelve la respuesta.
     */
    private static void atender(java.net.Socket socket) {
        try (java.net.Socket s = socket;
             java.io.DataInputStream in = new java.io.DataInputStream(s.getInputStream());
             java.io.DataOutputStream out = new java.io.DataOutputStream(s.getOutputStream())) {

            String mensaje = in.readUTF();
            String respuesta = procesar(mensaje);
            out.writeUTF(respuesta);
            out.flush();

        } catch (java.io.IOException e) {
            System.err.println("Error atendiendo conexión en Réplica Servidor1: " + e.getMessage());
        }
    }

    /**
     * Pre: mensaje contiene "OPERACION, val1, val2..." y longitud 1-3.
     * Post: Ejecuta PN/RN/ReadN sobre la copia en memoria con semántica bloqueante para RN/ReadN.
     */
    private static String procesar(String mensaje) {
        String[] partes = mensaje.split(",");
        if (partes.length < 2) {
            return "ERROR: Formato incorrecto.";
        }

        String operacion = partes[0].trim().toUpperCase();
        String[] valores = new String[partes.length - 1];
        for (int i = 1; i < partes.length; i++) {
            valores[i - 1] = partes[i].trim();
        }

        Tupla.Tupla tPeticion;
        try {
            tPeticion = new Tupla.Tupla(valores);
        } catch (Exception e) {
            return "ERROR: Tupla inválida: " + e.getMessage();
        }

        int len = tPeticion.getLongitud();
        if (len < 1 || len > 3) {
            return "ERROR: La réplica solo acepta tuplas de longitud 1 a 3.";
        }

        switch (operacion) {
            case "PN":
                return post(tPeticion);
            case "RN":
                return rnBloqueante(tPeticion);
            case "READN":
                return readBloqueante(tPeticion);
            default:
                return "ERROR: Operación no reconocida.";
        }
    }

    /**
     * Pre: t es una tupla de longitud 1-3.
     * Post: Guarda la tupla y despierta a un hilo bloqueado (si lo hay).
     */
    private static String post(Tupla.Tupla t) {
        try {
            mutex.acquire();
            try {
                listaTuplas.add(t);
            } finally {
                mutex.release();
            }
            hayNovedades.release();
            return "OK_REPLICA: Tupla replicada/almacenada.";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "ERROR_REPLICA: Interrupción en PN.";
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 1-3.
     * Post: Devuelve una tupla que encaje SIN eliminarla (bloqueante).
     */
    private static String readBloqueante(Tupla.Tupla patron) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (Tupla.Tupla t : listaTuplas) {
                        if (patron.encajaCon(t)) {
                            return "READN_OK_REPLICA: " + t.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                hayNovedades.acquire();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR_REPLICA: Interrupción en ReadN.";
            }
        }
    }

    /**
     * Pre: patron es una tupla patrón de longitud 1-3.
     * Post: Devuelve una tupla que encaje y la elimina (bloqueante).
     */
    private static String rnBloqueante(Tupla.Tupla patron) {
        while (true) {
            try {
                mutex.acquire();
                try {
                    for (int i = 0; i < listaTuplas.size(); i++) {
                        Tupla.Tupla t = listaTuplas.get(i);
                        if (patron.encajaCon(t)) {
                            listaTuplas.remove(i);
                            return "RN_OK_REPLICA: " + t.toString();
                        }
                    }
                } finally {
                    mutex.release();
                }

                hayNovedades.acquire();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "ERROR_REPLICA: Interrupción en RN.";
            }
        }
    }
}
