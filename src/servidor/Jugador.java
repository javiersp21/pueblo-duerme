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

	public Jugador(ConexionCliente conexion, Rol rol) {
		this.conexion = conexion;
		this.rol = rol;
	}

	public String getNick() {
		return conexion.getNick();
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

	public void enviarError(String codigo) {
		conexion.enviarError(codigo);
	}

	public void enviar(Mensaje m) {
		conexion.enviar(m);
	}
}
