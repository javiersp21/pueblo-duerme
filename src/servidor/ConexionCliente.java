package servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Atiende a un cliente: un hilo lee sus mensajes y los manda al gestor de salas o a su sala.
 * Es como el ClienteConexion de Javi pero en el lado del servidor
 *
 * Regla importante: enviar() nunca modifica la sala. Si falla, solo cierra el
 * socket. El "sala.quitar" lo hace el hilo que lee en el finally de run(), para no modificar mientras un hilo puede estar leyendo
 */
public class ConexionCliente implements Runnable {

	private final Socket socket;
	private final GestorSalas gestor;
	private Sala sala = null;  // sala a la que pertenece: creada  (sin unirse) o unida. Solo la toca el hilo lector
	private final BufferedReader in;
	private final PrintWriter out;
	private final Servidor servidor;

	private volatile String nick = null; // null hasta que se une a la sala
	private boolean abierta = true;

	public ConexionCliente(Socket socket, GestorSalas gestor, Servidor servidor) throws IOException {
		this.socket = socket;
		this.gestor = gestor;
		this.servidor = servidor;
		this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
		this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
	}

	public String getNick() {
		return nick;
	}

	void setNick(String nick) {
		this.nick = nick;
	}

	@Override
	public void run() {
		try {
			String linea;
			while ((linea = in.readLine()) != null) {
				Mensaje m = Mensaje.parsear(linea);
				if (m != null && !procesar(m)) {
					break;
				}
			}
		} catch (IOException e) {
			// conexión perdida: se hace lo mismo que con un SALIR
		} finally {
			Sala s = sala;
			if (s != null) {
				s.quitar(this);
				gestor.eliminarSiVacia(s);
			}
			cerrar();
			servidor.eliminarConexion(this);
			System.out.println("[Servidor] Conexion cerrada" + (nick != null ? " (" + nick + ")" : ""));
		}
	}

	/** Devuelve false si hay que terminar la conexión. */
	private boolean procesar(Mensaje m) {
		switch (m.getComando()) {
		case Protocolo.SALAS:
			enviar(gestor.listado());
			return true;
		case Protocolo.CREARSALA:
			crearSala(m);
			return true;
		case Protocolo.UNIRSE:
			unirse(m);
			return true;
		case Protocolo.EDITARSALA:
			if (estaUnido()) {
				sala.editar(this, m.getArgs());
			}
			return true;
		case Protocolo.EMPEZAR:
			if (estaUnido()) {
				sala.empezar(this);
			}
			return true;
		case Protocolo.CHAT:
			if (estaUnido()) {
				// si el texto llevaba '|' llega partido en varios argumentos: se vuelve a unir (y limpiarTexto lo sustituye)
				sala.chat(this, String.join(String.valueOf(Protocolo.SEPARADOR), m.getArgs()));
			}
			return true;
		case Protocolo.SALIR:
			return false;
		case Protocolo.VOTAR:
		case Protocolo.PASAR:
		case Protocolo.MATAR:
		case Protocolo.VER:
		case Protocolo.SALVAR:
			if (estaUnido()) {
				sala.accionPartida(this, m);
			}
			return true;
		case Protocolo.SALIR_SALA:
			salirDeSala();
			return true;
		default:
			if (estaUnido()) {
				enviarError(Protocolo.ERR_COMANDO_DESCONOCIDO);
			}
			return true;
		}
	}

	/** true si ya está en una sala; si no, le avisa con NO_UNIDO. */
	private boolean estaUnido() {
		if (nick == null) {
			enviarError(Protocolo.ERR_NO_UNIDO);
			return false;
		}
		return true;
	}

	/** CREARSALA|nombre|max|lobos|brujas|videntes -> SALACREADA|id, luego el cliente hace UNIRSE|id|nick */
	private void crearSala(Mensaje m) {
		if (sala != null) {
			enviarError(Protocolo.ERR_NO_PERMITIDO);
			return;
		}
		ConfigSala config = ConfigSala.parsear(m.getArgs());
		if (config == null) {
			enviarError(Protocolo.ERR_CONFIG_INVALIDA);
			return;
		}
		sala = gestor.crear(this, config);
		enviar(new Mensaje(Protocolo.SALACREADA, sala.getId()));
	}

	/** UNIRSE|idSala|nick */
	private void unirse(Mensaje m) {
		if (nick != null) {
			enviarError(Protocolo.ERR_NO_PERMITIDO);
			return;
		}
		Sala destino = gestor.buscar(m.getArg(0));
		if (destino == null) {
			enviarError(Protocolo.ERR_SALA_NO_EXISTE);
			return;
		}
		if (sala != null && sala != destino) {   // ya creó otra sala y aun no se ha unido
			enviarError(Protocolo.ERR_NO_PERMITIDO);
			return;
		}
		if (destino.unir(this, m.getArg(1))) {
			sala = destino;
		}
	}

	public synchronized void enviar(Mensaje m) {
		if (!abierta) {
			return;
		}
		out.print(m.serializar() + "\n");
		out.flush();
		if (out.checkError()) {
			cerrar();
		}
	}

	public void enviarError(String codigo) {
		enviar(new Mensaje(Protocolo.ERROR, codigo));
	}

	public void cerrar() {
		synchronized (this) {
			if (!abierta) {
				return;
			}
			abierta = false;
		}
		try {
			socket.close();
		} catch (IOException e) {
			// nada 
		}
	}
	
	private void salirDeSala() {
		if (sala != null) {
			sala.quitar(this);   // necesita el nick todavía puesto
			gestor.eliminarSiVacia(sala);
			sala = null;
		}
		nick = null;
		enviar(new Mensaje(Protocolo.SALIR_SALA));
	}
}
