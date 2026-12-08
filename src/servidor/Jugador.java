package servidor;

import comun.Mensaje;

/**
 * Un jugador dentro de una partida: su conexión, su rol y si sigue vivo.
 * Es el modelo del juego; ConexionCliente es solo el canal de red.
 */
public class Jugador {

	private final ConexionCliente conexion;
	private final Rol rol;
	private boolean vivo = true;
	private boolean usoMatar = false;    // bruja: ya ha usado su muerte
	private boolean usoSalvar = false;   // bruja: ya ha usado su salvación
	private final String nick;
	private boolean fuera = false;

	public Jugador(ConexionCliente conexion, Rol rol) {
		this.conexion = conexion;
		this.rol = rol;
		this.nick = conexion.getNick();
	}

	public String getNick() {
		return nick;
	}

	public Rol getRol() {
		return rol;
	}

	public boolean estaVivo() {
		return vivo;
	}

	public void matar() {
		vivo = false;
	}

	public boolean haUsadoMatar() { return usoMatar; }
	public void usarMatar() { usoMatar = true; }
	public boolean haUsadoSalvar() { return usoSalvar; }
	public void usarSalvar() { usoSalvar = true; }

	public synchronized void abandonar() {
		fuera = true;
	}

	public synchronized void enviarError(String codigo) {
		if (!fuera) conexion.enviarError(codigo);
	}

	public synchronized void enviar(Mensaje m) {
		if (!fuera) conexion.enviar(m);
	}
}
