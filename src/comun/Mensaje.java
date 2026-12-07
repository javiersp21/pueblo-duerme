package comun;

import java.util.ArrayList;
import java.util.List;

/**
 * Un mensaje del protocolo: un comando y una lista de argumentos.
 * Se usa igual en el servidor y en el cliente.
 *
 * Ejemplos:
 *   new Mensaje(Protocolo.UNIRSE, "ana").serializar()  ->  "UNIRSE|ana"
 *   Mensaje.parsear("CHAT|TODOS|ana|hola")            ->  comando CHAT, 3 argumentos
 */
public class Mensaje {

    private String comando;
    private List<String> args;
    
    public Mensaje(String comando) {
    	this(comando, new ArrayList<>());
    }
    
    public Mensaje(String comando, String arg) {
    	List<String> args = new ArrayList<>();
    	args.add(arg == null ? "" : arg);
    	this.comando = comando.trim().toUpperCase();
    	this.args = args;
    }
    

	public Mensaje(String comando, List<String> args) {
        this.comando = comando.trim().toUpperCase();
        this.args = args;
    }


    public String getComando() {
        return comando;
    }

    public int numArgs() {
        return args.size();
    }

    /** Argumento i-esimo, o cadena vacia si no existe (nunca lanza excepcion). */
    public String getArg(int i) {
        return (i >= 0 && i < args.size()) ? args.get(i) : "";
    }

    public List<String> getArgs() {
        return args;
    }

    /** Argumentos desde la posicion 'desde' hasta el final. */
    public List<String> getArgsDesde(int desde) {
        if (desde >= args.size()) {
            return new ArrayList<>();
        }
        return args.subList(Math.max(desde, 0), args.size());
    }

    public boolean es(String cmd) {
        return comando.equals(cmd);
    }

    /** Convierte el mensaje en la linea que se envia por el socket (sin el '\n'). */
    public String serializar() {
        StringBuilder sb = new StringBuilder(comando);
        for (String a : args) {
            sb.append(Protocolo.SEPARADOR).append(a);
        }
        return sb.toString();
    }

    /** Interpreta una linea recibida. Devuelve null si la linea esta vacia. */
    public static Mensaje parsear(String linea) {
        if (linea == null || linea.trim().isEmpty()) {
            return null;
        }
        String l=linea.trim();
        String[] partes = l.split("\\|", -1);
        if (partes[0].trim().isEmpty()) {
            return null;
        }
        List<String> resto = new ArrayList<>();
        for(int i=1;i<partes.length;i++) {
        	resto.add(partes[i]);
        }
        
        return new Mensaje(partes[0], resto);
    }

    @Override
    public String toString() {
        return serializar();
    }
}
