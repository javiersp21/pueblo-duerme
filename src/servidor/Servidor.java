package servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;

import comun.Protocolo;

/**
 * Acepta conexiones y atiende cada cliente en un pool de hilos (ConexionCliente).
 *
 * Para pararlo bien escribir "salir" en la consola del servidor.
 * "estado" muestra las conexiones y las salas.
 */
public class Servidor implements Runnable {

	static final int MAX_CONEXIONES = 200;

	private final int puerto;
	private final GestorSalas gestor = new GestorSalas();
	private final Set<ConexionCliente> conexiones = new HashSet<>();
	private final ExecutorService poolClientes = Executors.newCachedThreadPool();
	private ServerSocket servidor;
	private volatile boolean activo = true;

	public Servidor(int puerto) {
		this.puerto = puerto;
	}

	public static void main(String[] args) {
		int puerto = Protocolo.PUERTO_POR_DEFECTO;
		if (args.length > 0) {
			try {
				puerto = Integer.parseInt(args[0]);
			} catch (NumberFormatException e) {
				System.err.println("Puerto no válido: " + args[0]);
				return;
			}
		}
		Servidor s = new Servidor(puerto);
		try {
			s.abrir();
		} catch (IOException e) {
			System.err.println("[Servidor] No se pudo abrir el puerto " + puerto + ": " + e.getMessage());
			return;
		}
		new Thread(s, "servidor").start();
		s.leerConsola();
	}

	public void abrir() throws IOException {
		servidor = new ServerSocket(puerto);
		System.out.println("[Servidor] Escuchando en el puerto " + puerto + " (escribe \"salir\" para pararlo)");
		System.out.println("[Servidor] IP para los clientes: " + direccionesLocales());
	}

	private static String direccionesLocales() {
		List<String> ips = new ArrayList<>();
		try {
			for (NetworkInterface red : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				if (!red.isUp() || red.isLoopback()) continue;
				for (InetAddress dir : Collections.list(red.getInetAddresses())) {
					if (dir instanceof Inet4Address) {
						ips.add(dir.getHostAddress() );
					}
				}
			}
		} catch (SocketException e) {
			return "no se pudo obtener";
		}
		return ips.isEmpty() ? "127.0.0.1 (sin red)" : String.join(", ", ips);
	}

	@Override
	public void run() {
		try {
			while (activo) {
				Socket socket = servidor.accept();
				if (numConexiones() >= MAX_CONEXIONES) {
					System.out.println("[Servidor] Conexion rechazada (maximo " + MAX_CONEXIONES + "): " + socket.getRemoteSocketAddress());
					cerrarSilencioso(socket);
					continue;
				}
				System.out.println("[Servidor] Nueva conexion desde " + socket.getRemoteSocketAddress());
				try {
					ConexionCliente c = new ConexionCliente(socket, gestor, this);
					if (!aceptarCliente(c)) {
						c.cerrar();
					}
				} catch (IOException e) {
					System.err.println("[Servidor] Error al atender la conexion: " + e.getMessage());
					cerrarSilencioso(socket);
				}
			}
		} catch (IOException e) {
			if (activo) {   // si no es el accept() interrumpido con detener()
				System.err.println("[Servidor] Error en el servidor: " + e.getMessage());
			}
		} finally {
			detener();
		}
	}

	private synchronized boolean aceptarCliente(ConexionCliente c) {
		if (!activo || conexiones.size() >= MAX_CONEXIONES) {
			return false;
		}
		conexiones.add(c);
		poolClientes.execute(c);
		return true;
	}

	synchronized void eliminarConexion(ConexionCliente c) {
		conexiones.remove(c);
	}

	private synchronized int numConexiones() {
		return conexiones.size();
	}

	/** Cierre ordenado: deja de aceptar, apaga el pool y cierra a todos los clientes (cada hilo limpia su sala y su partida). */
	public void detener() {
		List<ConexionCliente> copia;
		synchronized (this) {
			if (!activo) {
				return;
			}
			activo = false;
			System.out.println("[Servidor] Deteniendo el servidor...");
			copia = new ArrayList<>(conexiones);
			poolClientes.shutdown();
		}
		try {
			if (servidor != null) {
				servidor.close();
			}
		} catch (IOException e) {
			// ya está cerrado
		}
		for (ConexionCliente c : copia) {
			c.cerrar();
		}
		System.out.println("[Servidor] Servidor detenido");
	}

	/** Lee comandos escritos en la consola del servidor desde el hilo principal: "estado" y "salir". */
	private void leerConsola() {
		Scanner teclado = new Scanner(System.in);
		while (activo && teclado.hasNextLine()) {
			String orden = teclado.nextLine().trim().toLowerCase();
			if (orden.equals("salir") || orden.equals("exit")) {
				detener();
				return;
			} else if (orden.equals("estado")) {
				System.out.println("[Estado] conexiones=" + numConexiones() + " salas=" + gestor.numSalas());
			} else if (!orden.isEmpty()) {
				System.out.println("Comandos: estado, salir");
			}
		}
	}

	private static void cerrarSilencioso(Socket socket) {
		try {
			socket.close();
		} catch (IOException ignorada) {
		}
	}
}
