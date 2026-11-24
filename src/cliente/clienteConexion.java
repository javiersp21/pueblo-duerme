package cliente;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.spi.AbstractResourceBundleProvider;

import comun.Mensaje;
import comun.Protocolo;

public class ClienteConexion implements Runnable {
	private ClienteUI interfaz;
	private Socket socket;
	private BufferedReader in;
	private PrintWriter out;
	private String ip;
	private boolean conectado;
	
	public ClienteConexion(ClienteUI c,String ip) {
		interfaz=c;
		this.ip=ip;
		conectado=false;
	}
	public void conectar() throws IOException{
		socket=new Socket(ip,Protocolo.PUERTO_POR_DEFECTO);
		in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
		out=new PrintWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8),true);
		conectado=true;
	}
	public void cerrar(String motivo) {
		synchronized (this) {
			if(!conectado) {
				return;
			}
			conectado=false;
		}
		try {
			socket.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
		if (motivo!=null) {
			interfaz.desconectar(motivo);
		}
	}
	
	@Override
	public void run() {
			String entrada;
			try {
			while ((entrada=in.readLine())!=null) {
				Mensaje m=Mensaje.parsear(entrada);
				if(m!=null) {
					interfaz.gestionar(Mensaje.parsear(entrada));
				}
				
			}
			cerrar("El servidor cerró la conexión");
			}catch (Exception e) {
				if(conectado) {
					cerrar("Error: "+e.getMessage());
				}
				
				
			}
				
		
	}
	
	public synchronized void enviar(Mensaje m) {
		if(conectado) {
			out.println(m.serializar());
			if(out.checkError()) {
				cerrar("Error al enviar");
			}
		}
			
		
	}

}
