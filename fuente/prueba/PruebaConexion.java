package com.axel.autoestereo;
import com.axel.alexia.*; import org.json.*; import java.util.*; import java.util.concurrent.*;
/** Contra el servidor DE VERDAD de Alexia (Control, Faro y Cifra de su repositorio). */
public class PruebaConexion {
  static int mal = 0; static void ve(String n, boolean b, Object d) { System.out.println((b ? "bien " : "MAL  ") + n + (b ? "" : "  -> " + d)); if (!b) mal++; }
  static volatile String haz = "", destino = "", pide = ""; static volatile long hazn, voz; static volatile boolean permite, suena; static Set<String> llaves = ConcurrentHashMap.newKeySet(); static List<String> ordenes = new CopyOnWriteArrayList<>();
  static java.security.KeyPair kp;
  static Control nuevo() throws Exception { Control c = new Control(new Control.Dueno() { public String codigo() { return "123456"; } public boolean llaveValida(String k) { return llaves.contains(k); } public String hola() { return "{\"id\":\"0123456789abcdef\",\"nombre\":\"Armor 30\"}"; }
    public String emparejar(String id, String n) { pide = n; if (!permite) return null; String k = "abcdef0123456789abcdef0123456789"; llaves.add(k); return k; }
    public String estadoJson() { try { return new JSONObject().put("pub", Cifra.publica(kp)).put("rp", 1).put("activa", true).put("haz", haz).put("hazn", hazn).put("destino", destino).put("voz", voz).put("modo", 0).toString(); } catch (Exception e) { return "{}"; } }
    public boolean orden(String o) { ordenes.add(o); if (o.equals("visto")) destino = ""; return true; }
    public void estereo(boolean s, boolean f, String n) { suena = s; if (f) mal++; }
    public String privado(String k, String d, String l) throws Exception { byte[] c = Cifra.comun(kp, k, l); String a = new JSONObject(Cifra.abrir(c, d)).getString("a"); return a.equals("red") ? Cifra.cerrar(c, "{\"red\":\"DIRECT-ax-Alexia0123\",\"clave\":\"0123456789abcdef01234567\"}") : null; } }, new byte[]{'x'}); c.iniciar(8787); return c; }
  static void espera(Callable<Boolean> x, int s) throws Exception { long f = System.currentTimeMillis() + s * 1000; while (!x.call() && System.currentTimeMillis() < f) Thread.sleep(50); }
  public static void main(String[] z) throws Exception {
    kp = Cifra.nueva(); Control c = nuevo(); FaroPrueba.prender("0123456789abcdef", "Armor 30", 8787);
    final Map<String, String> g = new ConcurrentHashMap<>(); final List<String> l = new CopyOnWriteArrayList<>();
    Enlace.Casa casa = new Enlace.Casa() { public String leer(String k) { return g.getOrDefault(k, ""); } public void guardar(String k, String v) { if (v.isEmpty()) g.remove(k); else g.put(k, v); } public List<String> claves() { return new ArrayList<>(g.keySet()); } public List<String> directas() { return Arrays.asList("127.0.0.1:8787"); } public Red.Telefono unir(String i) { return null; } public String cuento() { return "&s=1&f=0&n=F9212B"; } public void estado(JSONObject j) { } public void orden(String o) { l.add(o); } public void destino(String d) { l.add("DESTINO " + d); } public void perdido() { l.add("perdido"); } };
    final Enlace e = new Enlace(casa, 8788); e.arrancar();
    espera(() -> e.fase == Enlace.PERMISO && !pide.isEmpty(), 10); ve("encuentra a Alexia y pide permiso con su numero", e.fase == Enlace.PERMISO && e.numero.length() == 3, e.fase); ve("se presenta como", pide.equals("Auto Estéreo"), pide);
    permite = true; espera(() -> e.fase == Enlace.LISTO, 10); ve("queda conectada", e.fase == Enlace.LISTO && e.nombre.equals("Armor 30"), e.fase);
    espera(() -> g.containsKey("rp_red_0123456789abcdef"), 5); ve("recibe cifrada la red privada", "DIRECT-ax-Alexia0123".equals(g.get("rp_red_0123456789abcdef")), g); ve("Alexia sabe que suena en el estereo", suena, "");
    haz = "p:cumbia"; hazn = 5; long t = System.currentTimeMillis(); espera(() -> l.contains("p:cumbia"), 5); System.out.println("     orden en " + (System.currentTimeMillis() - t) + " ms"); Thread.sleep(2500); ve("la orden llega una sola vez", Collections.frequency(l, "p:cumbia") == 1, l);
    haz = "m:siguiente"; hazn = 6; Thread.sleep(1600); haz = "m:siguiente"; hazn = 7; Thread.sleep(1600); ve("dos siguientes son dos", Collections.frequency(l, "m:siguiente") == 2, l);
    String w = "https://waze.com/ul?ll=19.43,-99.13&navigate=yes"; destino = w; espera(() -> ordenes.contains("visto"), 5); Thread.sleep(900); ve("direccion de Waze: abre una vez y avisa", Collections.frequency(l, "DESTINO " + w) == 1 && destino.isEmpty(), l);
    destino = w; Thread.sleep(2500); ve("la misma direccion otra vez, tambien", Collections.frequency(l, "DESTINO " + w) == 2, l);
    destino = "https://malo.com/x"; Thread.sleep(1500); ve("una liga que no es de mapa no se abre", !l.toString().contains("malo"), l); destino = "";
    voz = 777; espera(() -> ordenes.contains("vozmal777"), 4); ve("la voz se le regresa al telefono en seguida", Collections.frequency(ordenes, "vozmal777") == 1, ordenes); voz = 0;
    c.detener(); espera(() -> e.fase != Enlace.LISTO, 15); ve("nota que se fue el telefono", e.fase != Enlace.LISTO && l.contains("perdido"), e.fase); Thread.sleep(3000);
    pide = ""; c = nuevo(); t = System.currentTimeMillis(); espera(() -> e.fase == Enlace.LISTO, 15); ve("se reconecta sola sin volver a pedir permiso", e.fase == Enlace.LISTO && pide.isEmpty(), e.fase); System.out.println("     reconexion en " + (System.currentTimeMillis() - t) + " ms");
    llaves.clear(); permite = false; espera(() -> e.fase == Enlace.PERMISO, 15); ve("si quitan el permiso lo vuelve a pedir", e.fase == Enlace.PERMISO, e.fase);
    System.out.println(mal == 0 ? "CONEXION: TODO BIEN" : "CONEXION: HAY " + mal + " FALLAS"); System.exit(mal);
  } }
