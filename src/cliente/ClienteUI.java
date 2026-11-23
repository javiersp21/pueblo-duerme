package cliente;

import comun.Mensaje;

public interface ClienteUI {
	public void gestionar(Mensaje m);
	public void desconectar(String motivo);
}
