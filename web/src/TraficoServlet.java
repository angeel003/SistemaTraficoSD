import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/*******************************************************
 * TraficoServlet: Panel web en Tomcat 9 para ver el
 * estado de las camaras UDP, los semaforos adaptativos,
 * las rutas optimas y el movimiento de los vehiculos
 * conectado directamente con las clases de src/.
 *******************************************************/
public class TraficoServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final int DENSIDAD_AUTO = 12;

    private static final String[] ENTRADAS_VALIDAS = {
        "Ext1-C1", "Ext2-C1", "Ext3-C3", "Ext4-C4", "Ext5-C6"
    };

    // Coordenadas de los 6 cruces en el SVG (800x310)
    private static final double[][] POS_CRUCES = {
        {135, 125}, // C1
        {355, 62},  // C2
        {640, 100}, // C3
        {245, 250}, // C4
        {450, 175}, // C5 (cruce de 3 entradas)
        {660, 238}  // C6
    };

    private static class TramoVisual {
        final String id;
        final double ax, ay, bx, by;
        final int origenCruce;  // 0 si es acceso exterior
        final int destinoCruce; // 1..6

        TramoVisual(String id, double ax, double ay, double bx, double by, int orig, int dest) {
            this.id = id;
            this.ax = ax;
            this.ay = ay;
            this.bx = bx;
            this.by = by;
            this.origenCruce = orig;
            this.destinoCruce = dest;
        }
    }

    private static class EstadoVisual {
        final int id;
        final String destino;
        String tramoVisual;
        String ultimoTramoLogico;
        final ArrayDeque<String> colaTramos = new ArrayDeque<>();
        double progreso;
        boolean parado;

        EstadoVisual(int id, String tramoInicial, String destino, double progresoInicial) {
            this.id = id;
            this.tramoVisual = tramoInicial;
            this.destino = destino;
            this.ultimoTramoLogico = tramoInicial;
            this.progreso = progresoInicial;
        }
    }

    private static final List<TramoVisual> TRAMOS_VIS = crearTramosVisuales();

    private static List<TramoVisual> crearTramosVisuales() {
        List<TramoVisual> lista = new ArrayList<>();
        lista.add(new TramoVisual("Ext1-C1", 22, 92, POS_CRUCES[0][0], POS_CRUCES[0][1], 0, 1));
        lista.add(new TramoVisual("Ext2-C1", 115, 16, POS_CRUCES[0][0], POS_CRUCES[0][1], 0, 1));
        lista.add(new TramoVisual("Ext3-C3", 688, 16, POS_CRUCES[2][0], POS_CRUCES[2][1], 0, 3));
        lista.add(new TramoVisual("Ext4-C4", 210, 298, POS_CRUCES[3][0], POS_CRUCES[3][1], 0, 4));
        lista.add(new TramoVisual("Ext5-C6", 778, 205, POS_CRUCES[5][0], POS_CRUCES[5][1], 0, 6));

        lista.add(crearTramoInterno("C1-C2", 1, 2));
        lista.add(crearTramoInterno("C5-C2", 5, 2));
        lista.add(crearTramoInterno("C2-C3", 2, 3));
        lista.add(crearTramoInterno("C1-C4", 1, 4));
        lista.add(crearTramoInterno("C1-C5", 1, 5));
        lista.add(crearTramoInterno("C6-C5", 6, 5));
        lista.add(crearTramoInterno("C4-C5", 4, 5));
        lista.add(crearTramoInterno("C3-C6", 3, 6));
        return lista;
    }

    private static TramoVisual crearTramoInterno(String id, int orig, int dest) {
        return new TramoVisual(id,
                POS_CRUCES[orig - 1][0], POS_CRUCES[orig - 1][1],
                POS_CRUCES[dest - 1][0], POS_CRUCES[dest - 1][1],
                orig, dest);
    }

    private SimulacionTrafico simulacion;
    private List<Coche> listaCoches;
    private CamaraCruce[] camaras;
    private Thread[] hilosCamaras;
    private Thread hiloTrafico;
    private Thread hiloFisica;
    private final Random azar = new Random();

    private final Map<Coche, EstadoVisual> estadosVisuales = new IdentityHashMap<>();
    // Coches que ya llegaron en SimulacionTrafico pero visualmente siguen entrando al cruce
    private final List<EstadoVisual> salientes = new ArrayList<>();
    private int siguienteIdCoche = 1;

    private volatile boolean ejecutando = true;
    private volatile boolean modoAutomatico = true;
    private volatile boolean pausado = false;
    private volatile int velocidadMs = 1500;
    private volatile String ultimoAviso = "";

    private final Object lockResumen = new Object();
    private String cachedCrucesAtascados = "[]";
    private String cachedCaminosM3 = "";
    private String cachedCaminosM4 = "";
    private String cachedRutaActual = "";
    private Set<String> cachedTramosRuta = Collections.emptySet();
    private Set<String> cachedVerdes = Collections.emptySet();
    private List<String[]> cachedFilasTramos = Collections.emptyList();
    private long ultimoResumenMs = 0L;

    @Override
    public void init() throws ServletException {
        simulacion = new SimulacionTrafico();
        listaCoches = simulacion.getCoches();

        synchronized (listaCoches) {
            while (listaCoches.size() > DENSIDAD_AUTO) {
                listaCoches.remove(listaCoches.size() - 1);
            }
            Map<String, Integer> conteo = new HashMap<>();
            for (Coche c : listaCoches) {
                int idx = conteo.getOrDefault(c.getTramoActual(), 0);
                conteo.put(c.getTramoActual(), idx + 1);
                double progIni = Math.max(0.10, 0.78 - idx * 0.14);
                estadosVisuales.put(c,
                        new EstadoVisual(siguienteIdCoche++, c.getTramoActual(), c.getDestino(), progIni));
            }
        }
        refrescarResumenCache();

        hiloTrafico = new Thread(new Runnable() {
            @Override
            public void run() {
                while (ejecutando) {
                    if (!pausado) {
                        avanzarUnTurno();
                    }
                    try {
                        Thread.sleep(velocidadMs);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        });
        hiloTrafico.setDaemon(true);
        hiloTrafico.start();

        hiloFisica = new Thread(new Runnable() {
            @Override
            public void run() {
                while (ejecutando) {
                    if (!pausado) {
                        actualizarFisicaVisual();
                    }
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        });
        hiloFisica.setDaemon(true);
        hiloFisica.start();

        camaras = new CamaraCruce[LanzadorCamaras.TRAMOS_CIUDAD.length];
        hilosCamaras = new Thread[LanzadorCamaras.TRAMOS_CIUDAD.length];
        for (int i = 0; i < LanzadorCamaras.TRAMOS_CIUDAD.length; i++) {
            String id = "C" + (i + 1);
            camaras[i] = new CamaraCruce(
                    id,
                    LanzadorCamaras.TRAMOS_CIUDAD[i],
                    listaCoches,
                    LanzadorCamaras.HOST_SERVIDOR,
                    LanzadorCamaras.PUERTO_UDP);
            hilosCamaras[i] = new Thread(camaras[i]);
            hilosCamaras[i].setDaemon(true);
            hilosCamaras[i].start();
        }
    }

    private void avanzarUnTurno() {
        synchronized (listaCoches) {
            if (modoAutomatico) {
                simulacion.moverCoches();
            } else {
                Set<Coche> conocidos = Collections.newSetFromMap(new IdentityHashMap<Coche, Boolean>());
                conocidos.addAll(listaCoches);
                simulacion.moverCoches();
                listaCoches.removeIf(c -> !conocidos.contains(c));
            }
            sincronizarEstadosCoches();
        }
        refrescarResumenCache();
    }

    // Mantiene sincronizados los estados visuales y pasa a 'salientes' los coches que ya completaron ruta
    private void sincronizarEstadosCoches() {
        Set<Coche> activos = Collections.newSetFromMap(new IdentityHashMap<Coche, Boolean>());
        activos.addAll(listaCoches);

        Iterator<Map.Entry<Coche, EstadoVisual>> it = estadosVisuales.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Coche, EstadoVisual> entry = it.next();
            if (!activos.contains(entry.getKey())) {
                EstadoVisual salido = entry.getValue();
                if (salido.progreso < 0.99 || !salido.colaTramos.isEmpty()) {
                    salientes.add(salido);
                }
                it.remove();
            }
        }

        for (Coche c : listaCoches) {
            String tramoLogico = c.getTramoActual();
            EstadoVisual ev = obtenerOCrearEstado(c, tramoLogico);
            if (!tramoLogico.equals(ev.ultimoTramoLogico)) {
                ev.ultimoTramoLogico = tramoLogico;
                if (ev.colaTramos.isEmpty() || !tramoLogico.equals(ev.colaTramos.peekLast())) {
                    if (ev.colaTramos.size() >= 3) {
                        ev.colaTramos.pollFirst();
                    }
                    ev.colaTramos.addLast(tramoLogico);
                }
            }
        }
    }

    // Avanza suavemente los coches por su calle actual hasta llegar al cruce correspondiente
    private void actualizarFisicaVisual() {
        Set<String> verdesActuales;
        String atascadosActuales;
        synchronized (lockResumen) {
            verdesActuales = cachedVerdes;
            atascadosActuales = cachedCrucesAtascados;
        }

        double paso = (50.0 / Math.max(400, velocidadMs)) * 1.15;
        synchronized (listaCoches) {
            sincronizarEstadosCoches();

            // 1. Coches que ya terminaron en SimulacionTrafico: terminan de entrar al cruce destino
            Iterator<EstadoVisual> itSal = salientes.iterator();
            while (itSal.hasNext()) {
                EstadoVisual s = itSal.next();
                s.parado = false;
                s.progreso += paso * 1.35;
                if (s.progreso >= 1.0) {
                    if (!s.colaTramos.isEmpty()) {
                        s.tramoVisual = s.colaTramos.pollFirst();
                        s.progreso = 0.0;
                    } else {
                        itSal.remove();
                    }
                }
            }

            // 2. Coches activos ordenados por avance dentro de cada calle (no retroceden)
            Map<String, List<EstadoVisual>> porTramo = new HashMap<>();
            for (Coche c : listaCoches) {
                EstadoVisual ev = obtenerOCrearEstado(c, c.getTramoActual());
                porTramo.computeIfAbsent(ev.tramoVisual, k -> new ArrayList<EstadoVisual>()).add(ev);
            }

            Comparator<EstadoVisual> porProgresoDesc = new Comparator<EstadoVisual>() {
                @Override
                public int compare(EstadoVisual a, EstadoVisual b) {
                    return Double.compare(b.progreso, a.progreso);
                }
            };

            for (Map.Entry<String, List<EstadoVisual>> entry : porTramo.entrySet()) {
                String tramo = entry.getKey();
                List<EstadoVisual> enVia = entry.getValue();
                enVia.sort(porProgresoDesc);

                String cruceDest = tramo.substring(tramo.indexOf('-') + 1);
                boolean enVerde = verdesActuales.contains(tramo);
                boolean cruceAtascado = atascadosActuales.contains(cruceDest);

                for (int posCola = 0; posCola < enVia.size(); posCola++) {
                    EstadoVisual ev = enVia.get(posCola);
                    if (!ev.colaTramos.isEmpty()) {
                        ev.progreso += paso * 1.35;
                        ev.parado = false;
                        if (ev.progreso >= 1.0) {
                            ev.tramoVisual = ev.colaTramos.pollFirst();
                            ev.progreso = 0.0;
                        }
                    } else {
                        double maxProg = Math.max(0.08, 0.84 - posCola * 0.12);
                        if (ev.progreso < maxProg) {
                            ev.progreso = Math.min(maxProg, ev.progreso + paso);
                        }
                        ev.parado = (ev.progreso >= maxProg - 0.015) && (!enVerde || cruceAtascado || posCola > 0);
                    }
                }
            }
        }
    }

    private EstadoVisual obtenerOCrearEstado(Coche c, String tramo) {
        EstadoVisual ev = estadosVisuales.get(c);
        if (ev == null) {
            ev = new EstadoVisual(siguienteIdCoche++, tramo, c.getDestino(), 0.0);
            estadosVisuales.put(c, ev);
        }
        return ev;
    }

    private void refrescarResumenCache() {
        String resumen = simulacion.getResumen();
        String[] lineas = resumen.split("\\r?\\n");

        String crucesAtascados = "[]";
        String caminosM3 = "";
        String caminosM4 = "";
        String rutaActual = "";
        List<String[]> filas = new ArrayList<>();
        Set<String> verdes = new HashSet<>();

        for (String linea : lineas) {
            if (linea.startsWith("Cruces atascados:")) {
                crucesAtascados = linea.substring("Cruces atascados:".length()).trim();
            } else if (linea.startsWith("Caminos C1->C6 (M^3):")) {
                caminosM3 = linea.substring("Caminos C1->C6 (M^3):".length()).trim();
            } else if (linea.startsWith("Caminos C1->C6 (M^4):")) {
                caminosM4 = linea.substring("Caminos C1->C6 (M^4):".length()).trim();
            } else if (linea.startsWith("Ruta actual C1->C6:")) {
                rutaActual = linea.substring("Ruta actual C1->C6:".length()).trim();
            } else if (linea.contains(" -> ")) {
                String[] partes = linea.split(" -> ", 2);
                String tramo = partes[0].trim();
                String[] campos = partes[1].split("\\|");
                if (campos.length == 4) {
                    String r = campos[0].replace("Reales:", "").trim();
                    String u = campos[1].replace("UDP:", "").trim();
                    String b = campos[2].replace("Bonus:", "").trim();
                    String s = campos[3].trim();
                    if ("VERDE".equalsIgnoreCase(s)) {
                        verdes.add(tramo);
                    }
                    filas.add(new String[]{tramo, r, u, b, s});
                }
            }
        }

        Set<String> tramosRuta = extraerTramosDeRuta(rutaActual);
        synchronized (lockResumen) {
            cachedCrucesAtascados = crucesAtascados;
            cachedCaminosM3 = caminosM3;
            cachedCaminosM4 = caminosM4;
            cachedRutaActual = rutaActual;
            cachedTramosRuta = tramosRuta;
            cachedVerdes = verdes;
            cachedFilasTramos = filas;
            ultimoResumenMs = System.currentTimeMillis();
        }
    }

    private List<String> destinosAlcanzables(String entrada) {
        String cruce = entrada.substring(entrada.indexOf('-') + 1);
        List<String> destinos = new ArrayList<>();
        if (cruce.equals("C1")) {
            Collections.addAll(destinos, "C2", "C3", "C4", "C5", "C6");
        } else if (cruce.equals("C3")) {
            Collections.addAll(destinos, "C6", "C5", "C2");
        } else if (cruce.equals("C4")) {
            Collections.addAll(destinos, "C5", "C2", "C3", "C6");
        } else if (cruce.equals("C6")) {
            Collections.addAll(destinos, "C5", "C2", "C3");
        }
        return destinos;
    }

    private int contarCochesEnTramo(String tramo) {
        int c = 0;
        for (Coche co : listaCoches) {
            if (co.getTramoActual().equals(tramo)) {
                c++;
            }
        }
        return c;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if ("1".equals(request.getParameter("estado"))) {
            response.setContentType("application/json; charset=UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getWriter().print(construirJsonEstado());
            return;
        }

        response.setContentType("text/html; charset=UTF-8");
        PrintWriter out = response.getWriter();

        out.println("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
        out.println("<title>Control de Trafico Urbano - SD</title>");
        out.println("<style>");
        out.println("body { font-family: 'Segoe UI', system-ui, sans-serif; margin: 18px; background: #f1f5f9; color: #0f172a; font-size: 13px; }");
        out.println(".contenedor { max-width: 1040px; margin: 0 auto; }");
        out.println("h1 { margin: 0 0 4px 0; font-size: 21px; color: #0f172a; }");
        out.println(".sub { margin: 0 0 14px 0; color: #475569; font-size: 13px; }");
        out.println(".caja { background: #fff; border: 1px solid #e2e8f0; border-radius: 10px; box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06); padding: 14px 16px; margin-bottom: 14px; }");
        out.println(".caja h2 { font-size: 14px; margin: 0 0 10px 0; padding-bottom: 6px; border-bottom: 1px solid #e2e8f0; color: #0f172a; }");
        out.println(".fila { display: flex; flex-wrap: wrap; gap: 14px; align-items: flex-start; }");
        out.println(".col-izq { flex: 1.55; min-width: 500px; }");
        out.println(".col-der { flex: 1; min-width: 295px; }");
        out.println(".botones { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 10px; }");
        out.println("button { padding: 6px 11px; font-size: 12px; font-weight: 600; border-radius: 6px; border: 1px solid #cbd5e1; background: #f8fafc; color: #1e293b; cursor: pointer; transition: background 0.15s; }");
        out.println("button:hover { background: #e2e8f0; }");
        out.println("select { padding: 6px 9px; font-size: 12px; border-radius: 6px; border: 1px solid #cbd5e1; background: #fff; color: #1e293b; }");
        out.println(".btn-activo { background: #1e3a8a; color: #fff; border-color: #1e3a8a; }");
        out.println(".btn-activo:hover { background: #1e40af; }");
        out.println(".btn-primario { background: #2563eb; color: #fff; border-color: #2563eb; }");
        out.println(".btn-primario:hover { background: #1d4ed8; }");
        out.println(".btn-rojo { background: #dc2626; color: #fff; border-color: #dc2626; }");
        out.println(".btn-rojo:hover { background: #b91c1c; }");
        out.println("table { width: 100%; border-collapse: collapse; margin-top: 8px; }");
        out.println("th, td { border: 1px solid #e2e8f0; padding: 6px 8px; text-align: center; }");
        out.println("th { background: #1e293b; color: #fff; font-weight: 600; }");
        out.println("tbody tr:nth-child(even) { background: #f8fafc; }");
        out.println(".pill { display: inline-block; padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 700; }");
        out.println(".VERDE { background: #dcfce7; color: #166534; }");
        out.println(".ROJO { background: #fee2e2; color: #991b1b; }");
        out.println(".aviso { background: #eff6ff; border: 1px solid #bfdbfe; border-radius: 8px; color: #1e3a8a; padding: 8px 12px; margin-bottom: 12px; }");
        out.println(".leyenda { display: flex; flex-wrap: wrap; gap: 12px 16px; align-items: center; margin-top: 10px; padding-top: 8px; border-top: 1px solid #e2e8f0; color: #475569; font-size: 12px; }");
        out.println(".leyenda-item { display: inline-flex; align-items: center; gap: 5px; }");
        out.println(".ico-coche { display: inline-block; width: 11px; height: 11px; border-radius: 50%; background: #2563eb; border: 1.5px solid #cbd5e1; }");
        out.println(".ico-parado { display: inline-block; width: 11px; height: 11px; border-radius: 50%; background: #2563eb; border: 2px solid #dc2626; }");
        out.println(".ico-verde { display: inline-block; width: 10px; height: 10px; border-radius: 50%; background: #16a34a; border: 1.5px solid #1e293b; }");
        out.println(".ico-rojo { display: inline-block; width: 10px; height: 10px; border-radius: 50%; background: #dc2626; border: 1.5px solid #1e293b; }");
        out.println(".ico-ruta { display: inline-block; width: 18px; height: 3px; border-radius: 2px; background: #2563eb; }");
        out.println(".lista-coches-wrap { margin-top: 10px; padding-top: 8px; border-top: 1px solid #e2e8f0; }");
        out.println(".lista-titulo { font-size: 12px; font-weight: 600; color: #334155; margin-bottom: 6px; }");
        out.println(".grid-coches { display: flex; flex-wrap: wrap; gap: 6px; }");
        out.println(".tag-coche { display: inline-flex; align-items: center; gap: 5px; padding: 3px 8px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 11.5px; color: #334155; }");
        out.println(".tag-id { font-weight: 700; color: #0f172a; }");
        out.println(".tag-dest { font-weight: 700; color: #1e3a8a; }");
        out.println(".tag-wait { width: 6px; height: 6px; border-radius: 50%; background: #dc2626; display: inline-block; }");
        out.println("</style></head><body><div class='contenedor'>");

        out.println("<h1>Control de Trafico Urbano (Tomcat 9)</h1>");
        out.println("<p class='sub'>Camaras UDP en " + escaparHtml(LanzadorCamaras.HOST_SERVIDOR) + ":"
                + LanzadorCamaras.PUERTO_UDP + " | Todas las Ext* son entradas; los coches salen al llegar a su cruce destino</p>");

        out.println("<div id='caja-aviso' class='aviso' style='display:"
                + (ultimoAviso != null && !ultimoAviso.isEmpty() ? "block" : "none") + ";'>"
                + escaparHtml(ultimoAviso) + "</div>");

        out.println("<div class='fila'>");
        out.println("<div class='col-izq'><div class='caja'>");
        out.println("<h2>Mapa de cruces y semaforos</h2>");
        dibujarMapaSVG(out);
        out.println("<div class='leyenda'>");
        out.println("<span class='leyenda-item'><span class='ico-coche'></span>Vehiculo circulando (el numero indica destino C2..C6)</span>");
        out.println("<span class='leyenda-item'><span class='ico-parado'></span>Esperando en semaforo o atasco</span>");
        out.println("<span class='leyenda-item'><span class='ico-verde'></span>Semaforo abierto</span>");
        out.println("<span class='leyenda-item'><span class='ico-rojo'></span>Semaforo cerrado</span>");
        out.println("<span class='leyenda-item'><span class='ico-ruta'></span>Ruta optima C1-&gt;C6</span>");
        out.println("</div>");
        out.println("<div id='lista-coches' class='lista-coches-wrap'></div>");
        out.println("</div></div>");

        out.println("<div class='col-der'>");
        out.println("<div class='caja'>");
        out.println("<h2>Modo y velocidad</h2><div class='botones'>");
        out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='modo'><input type='hidden' name='valor' value='auto'><button id='btn-auto' type='submit'>Automatico (12)</button></form>");
        out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='modo'><input type='hidden' name='valor' value='manual'><button id='btn-manual' type='submit'>Manual (0)</button></form>");
        out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='pausa'><button id='btn-pausa' type='submit'>Pausar</button></form>");
        out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='velocidad'><input type='hidden' name='ms' value='1500'><button id='btn-vel-1500' type='submit'>Vel: 1,5s</button></form>");
        out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='velocidad'><input type='hidden' name='ms' value='800'><button id='btn-vel-800' type='submit'>Vel: 0,8s</button></form>");
        out.println("</div>");

        out.println("<div style='font-weight:600;color:#0f172a;margin-top:4px;'>Lanzar coches desde entrada</div>");
        out.println("<form method='post' action='panel' style='display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;'>");
        out.println("<input type='hidden' name='accion' value='anadir'>");
        out.println("<select name='entrada'>");
        for (String ent : ENTRADAS_VALIDAS) {
            out.println("<option value='" + ent + "'>" + ent + "</option>");
        }
        out.println("</select>");
        out.println("<select name='destino'>");
        out.println("<option value='AUTO'>Aleatorio</option>");
        for (int i = 2; i <= 6; i++) {
            out.println("<option value='C" + i + "'>Destino C" + i + "</option>");
        }
        out.println("</select>");
        out.println("<select name='cantidad'>");
        out.println("<option value='1'>1</option><option value='2' selected>2</option><option value='3'>3</option>");
        out.println("</select>");
        out.println("<button class='btn-primario' type='submit'>Anadir</button>");
        out.println("</form>");
        out.println("</div>");

        out.println("<div class='caja'>");
        out.println("<h2>Atascar / desatascar cruce</h2><div class='botones'>");
        for (int i = 1; i <= LanzadorCamaras.TRAMOS_CIUDAD.length; i++) {
            String cruce = "C" + i;
            out.println("<form method='post' action='panel' style='margin:0;'><input type='hidden' name='accion' value='atasco'><input type='hidden' name='cruce' value='" + cruce + "'><button id='btn-atasco-" + cruce + "' type='submit'>" + cruce + "</button></form>");
        }
        out.println("</div>");
        out.println("<div id='ruta-texto' style='font-weight:600;color:#1d4ed8;margin-top:6px;display:none;'></div>");
        out.println("<div id='estado-texto' style='color:#475569;margin-top:4px;'>...</div>");
        out.println("</div>");
        out.println("</div>");
        out.println("</div>");

        out.println("<div class='caja'>");
        out.println("<h2>Tramos, conteo UDP y semaforos</h2>");
        out.println("<table><thead><tr><th>Tramo</th><th>Reales</th><th>UDP</th><th>Bonus</th><th>Semaforo</th></tr></thead>");
        out.println("<tbody id='cuerpo-tabla'></tbody></table>");
        out.println("</div>");

        out.println("</div>");
        imprimirScriptTiempoReal(out);
        out.println("</body></html>");
        out.close();
    }

    private void dibujarMapaSVG(PrintWriter out) {
        out.println("<svg id='mapa-svg' viewBox='0 0 800 310' style='width:100%;height:auto;background:#f8fafc;border:1px solid #cbd5e1;border-radius:8px;'>");
        out.println("<defs>");
        out.println("<marker id='flecha' viewBox='0 0 10 10' refX='8' refY='5' markerWidth='5' markerHeight='5' orient='auto-start-reverse'><path d='M 0 1 L 10 5 L 0 9 z' fill='#94a3b8'/></marker>");
        out.println("<marker id='flecha-ruta' viewBox='0 0 10 10' refX='8' refY='5' markerWidth='5' markerHeight='5' orient='auto-start-reverse'><path d='M 0 1 L 10 5 L 0 9 z' fill='#2563eb'/></marker>");
        out.println("</defs>");

        // Calles de fondo
        out.println("<g>");
        for (TramoVisual t : TRAMOS_VIS) {
            out.printf(Locale.US,
                    "<line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f' stroke='#cbd5e1' stroke-width='18' stroke-linecap='round' />%n",
                    t.ax, t.ay, t.bx, t.by);
        }
        out.println("</g>");

        // Flechas guia
        out.println("<g>");
        for (TramoVisual t : TRAMOS_VIS) {
            double dx = t.bx - t.ax;
            double dy = t.by - t.ay;
            double len = Math.hypot(dx, dy);
            double ux = dx / len;
            double uy = dy / len;
            double padIni = (t.origenCruce > 0) ? 22.0 : 8.0;
            double padFin = 27.0;
            String dash = (t.origenCruce == 0) ? " stroke-dasharray='5,4'" : "";
            out.printf(Locale.US,
                    "<line id='via-%s' x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f' stroke='#94a3b8' stroke-width='2'%s marker-end='url(#flecha)' />%n",
                    t.id, t.ax + ux * padIni, t.ay + uy * padIni, t.bx - ux * padFin, t.by - uy * padFin, dash);
        }
        out.println("</g>");

        out.println("<rect x='6' y='68' width='34' height='16' rx='4' fill='#475569'/><text x='23' y='79' font-size='9.5' font-weight='bold' fill='#ffffff' text-anchor='middle'>Ext1</text>");
        out.println("<rect x='98' y='4' width='34' height='16' rx='4' fill='#475569'/><text x='115' y='15' font-size='9.5' font-weight='bold' fill='#ffffff' text-anchor='middle'>Ext2</text>");
        out.println("<rect x='671' y='4' width='34' height='16' rx='4' fill='#475569'/><text x='688' y='15' font-size='9.5' font-weight='bold' fill='#ffffff' text-anchor='middle'>Ext3</text>");
        out.println("<rect x='166' y='289' width='34' height='16' rx='4' fill='#475569'/><text x='183' y='300' font-size='9.5' font-weight='bold' fill='#ffffff' text-anchor='middle'>Ext4</text>");
        out.println("<rect x='756' y='215' width='34' height='16' rx='4' fill='#475569'/><text x='773' y='226' font-size='9.5' font-weight='bold' fill='#ffffff' text-anchor='middle'>Ext5</text>");

        // Coches debajo de la capa de cruces para que entren limpios al centro al girar o salir
        out.println("<g id='capa-coches'></g>");

        out.println("<g>");
        for (int i = 1; i <= 6; i++) {
            String id = "C" + i;
            double cx = POS_CRUCES[i - 1][0];
            double cy = POS_CRUCES[i - 1][1];

            for (TramoVisual t : TRAMOS_VIS) {
                if (t.destinoCruce == i) {
                    double dx = t.bx - t.ax;
                    double dy = t.by - t.ay;
                    double len = Math.hypot(dx, dy);
                    double sx = cx - (dx / len) * 22.0;
                    double sy = cy - (dy / len) * 22.0;
                    out.printf(Locale.US,
                            "<circle id='sem-%s' cx='%.1f' cy='%.1f' r='6.5' fill='#dc2626' stroke='#1e293b' stroke-width='1.5'><title>%s</title></circle>%n",
                            t.id, sx, sy, t.id);
                }
            }

            out.printf(Locale.US,
                    "<circle id='nodo-%s' cx='%.1f' cy='%.1f' r='16' fill='#1e293b' stroke='#ffffff' stroke-width='2' />%n",
                    id, cx, cy);
            out.printf(Locale.US,
                    "<text x='%.1f' y='%.1f' font-size='11' font-weight='bold' fill='#ffffff' text-anchor='middle'>%s</text>%n",
                    cx, cy + 4.0, id);
            out.printf(Locale.US,
                    "<rect x='%.1f' y='%.1f' width='48' height='16' rx='4' fill='#ffffff' stroke='#cbd5e1' />%n",
                    cx + 17, cy + 11.0);
            out.printf(Locale.US,
                    "<text id='placa-%s' x='%.1f' y='%.1f' font-size='9.5' font-weight='bold' fill='#1e293b' text-anchor='middle'>...</text>%n",
                    id, cx + 41, cy + 22.0);
        }
        out.println("</g></svg>");
    }

    private void imprimirScriptTiempoReal(PrintWriter out) {
        out.println("<script>");
        out.println("(function() {");
        out.println("  var svgNS = 'http://www.w3.org/2000/svg';");
        out.println("  var capaCoches = document.getElementById('capa-coches');");

        // Los extremos llegan al centro del cruce (pad=0) para empalmar sin saltos bajo el circulo
        out.println("  var TRAMOS = {");
        for (int idx = 0; idx < TRAMOS_VIS.size(); idx++) {
            TramoVisual t = TRAMOS_VIS.get(idx);
            String comma = (idx < TRAMOS_VIS.size() - 1) ? "," : "";
            out.printf(Locale.US, "    '%s': [%.1f, %.1f, %.1f, %.1f]%s%n",
                    t.id, t.ax, t.ay, t.bx, t.by, comma);
        }
        out.println("  };");

        out.println("  var CRUCES_TRAMOS = {");
        for (int i = 0; i < LanzadorCamaras.TRAMOS_CIUDAD.length; i++) {
            out.print("    'C" + (i + 1) + "': [");
            for (int j = 0; j < LanzadorCamaras.TRAMOS_CIUDAD[i].length; j++) {
                if (j > 0) out.print(",");
                out.print("'" + LanzadorCamaras.TRAMOS_CIUDAD[i][j] + "'");
            }
            out.println("]" + (i < LanzadorCamaras.TRAMOS_CIUDAD.length - 1 ? "," : ""));
        }
        out.println("  };");

        out.println("  var elemsCoches = {};");
        out.println("  var estadoCoches = {};");
        out.println("  var peticionEnCurso = false;");

        out.println("  function actualizarTodo() {");
        out.println("    if (peticionEnCurso) return;");
        out.println("    peticionEnCurso = true;");
        out.println("    fetch('panel?estado=1').then(function(r){ return r.json(); }).then(function(d){");
        out.println("      document.getElementById('btn-auto').className = d.modoAutomatico ? 'btn-activo' : '';");
        out.println("      document.getElementById('btn-manual').className = !d.modoAutomatico ? 'btn-activo' : '';");
        out.println("      document.getElementById('btn-vel-1500').className = d.velocidadMs === 1500 ? 'btn-activo' : '';");
        out.println("      document.getElementById('btn-vel-800').className = d.velocidadMs === 800 ? 'btn-activo' : '';");
        out.println("      document.getElementById('btn-pausa').textContent = d.pausado ? 'Reanudar' : 'Pausar';");

        out.println("      var av = document.getElementById('caja-aviso');");
        out.println("      if (d.ultimoAviso) { av.style.display = 'block'; av.textContent = d.ultimoAviso; } else { av.style.display = 'none'; }");

        out.println("      var rt = document.getElementById('ruta-texto');");
        out.println("      if (d.rutaActual) { rt.style.display = 'block'; rt.textContent = 'Ruta actual C1->C6: ' + d.rutaActual; } else { rt.style.display = 'none'; }");
        out.println("      var partesEst = ['Coches activos: ' + d.totalCoches];");
        out.println("      if (d.caminosM3) partesEst.push('M^3: ' + d.caminosM3);");
        out.println("      if (d.caminosM4) partesEst.push('M^4: ' + d.caminosM4);");
        out.println("      partesEst.push('Atascados: ' + d.crucesAtascados);");
        out.println("      document.getElementById('estado-texto').textContent = partesEst.join(' | ');");

        out.println("      var udpPorTramo = {};");
        out.println("      var rutaSet = {}; d.tramosRuta.forEach(function(t){ rutaSet[t] = true; });");
        out.println("      var filas = '';");
        out.println("      for (var i = 0; i < d.tramos.length; i++) {");
        out.println("        var t = d.tramos[i]; udpPorTramo[t.nombre] = t.udp;");
        out.println("        var via = document.getElementById('via-' + t.nombre);");
        out.println("        if (via) {");
        out.println("          var enRuta = !!rutaSet[t.nombre];");
        out.println("          via.setAttribute('stroke', enRuta ? '#2563eb' : '#94a3b8');");
        out.println("          via.setAttribute('stroke-width', enRuta ? '3.2' : '2');");
        out.println("          via.setAttribute('marker-end', enRuta ? 'url(#flecha-ruta)' : 'url(#flecha)');");
        out.println("        }");
        out.println("        var sem = document.getElementById('sem-' + t.nombre);");
        out.println("        if (sem) sem.setAttribute('fill', t.verde ? '#16a34a' : '#dc2626');");
        out.println("        filas += '<tr><td><b>' + t.nombre + '</b></td><td>' + t.reales + '</td><td>' + t.udp + '</td><td>' + t.bonus + '</td><td><span class=\"pill ' + (t.verde ? 'VERDE' : 'ROJO') + '\">' + (t.verde ? 'VERDE' : 'rojo') + '</span></td></tr>';");
        out.println("      }");
        out.println("      document.getElementById('cuerpo-tabla').innerHTML = filas;");

        out.println("      for (var c = 1; c <= 6; c++) {");
        out.println("        var cid = 'C' + c;");
        out.println("        var ats = d.crucesAtascados.indexOf(cid) !== -1;");
        out.println("        document.getElementById('nodo-' + cid).setAttribute('fill', ats ? '#dc2626' : '#1e293b');");
        out.println("        var btnA = document.getElementById('btn-atasco-' + cid);");
        out.println("        btnA.className = ats ? 'btn-rojo' : '';");
        out.println("        btnA.textContent = ats ? (cid + ' (ATASCO)') : cid;");
        out.println("        var vals = CRUCES_TRAMOS[cid].map(function(tr){ return udpPorTramo[tr] || 0; });");
        out.println("        document.getElementById('placa-' + cid).textContent = vals.join(' | ');");
        out.println("      }");

        out.println("      var presentes = {};");
        out.println("      for (var k = 0; k < d.coches.length; k++) {");
        out.println("        var co = d.coches[k];");
        out.println("        var coords = TRAMOS[co.tramo]; if (!coords) continue;");
        out.println("        var tx = coords[0] + (coords[2] - coords[0]) * co.prog;");
        out.println("        var ty = coords[1] + (coords[3] - coords[1]) * co.prog;");
        out.println("        var num = co.destino.replace('C', '');");
        out.println("        presentes[co.id] = true;");
        out.println("        if (!elemsCoches[co.id]) {");
        out.println("          var g = document.createElementNS(svgNS, 'g');");
        out.println("          g.setAttribute('transform', 'translate(' + tx.toFixed(1) + ',' + ty.toFixed(1) + ')');");
        out.println("          var circ = document.createElementNS(svgNS, 'circle');");
        out.println("          circ.setAttribute('r', '6.8'); circ.setAttribute('fill', '#2563eb');");
        out.println("          circ.setAttribute('stroke', co.parado ? '#dc2626' : '#ffffff'); circ.setAttribute('stroke-width', '1.6');");
        out.println("          var txt = document.createElementNS(svgNS, 'text');");
        out.println("          txt.setAttribute('y', '3.1'); txt.setAttribute('text-anchor', 'middle');");
        out.println("          txt.setAttribute('font-size', '8.8'); txt.setAttribute('font-weight', 'bold'); txt.setAttribute('fill', '#ffffff');");
        out.println("          txt.textContent = num;");
        out.println("          var tt = document.createElementNS(svgNS, 'title');");
        out.println("          g.appendChild(tt); g.appendChild(circ); g.appendChild(txt);");
        out.println("          capaCoches.appendChild(g);");
        out.println("          elemsCoches[co.id] = g;");
        out.println("          estadoCoches[co.id] = { x: tx, y: ty, tx: tx, ty: ty };");
        out.println("        }");
        out.println("        var st = estadoCoches[co.id];");
        out.println("        st.tx = tx; st.ty = ty;");
        out.println("        var gEl = elemsCoches[co.id];");
        out.println("        gEl.querySelector('circle').setAttribute('stroke', co.parado ? '#dc2626' : '#ffffff');");
        out.println("        gEl.querySelector('title').textContent = 'Coche #' + co.id + ': ' + co.tramo + ' -> ' + co.destino;");
        out.println("      }");
        out.println("      for (var idKey in elemsCoches) {");
        out.println("        if (!presentes[idKey]) { capaCoches.removeChild(elemsCoches[idKey]); delete elemsCoches[idKey]; delete estadoCoches[idKey]; }");
        out.println("      }");

        out.println("      var lc = document.getElementById('lista-coches');");
        out.println("      if (d.coches.length === 0) {");
        out.println("        lc.innerHTML = '<div class=\"lista-titulo\">Vehiculos en circulacion</div><span style=\"color:#64748b;font-size:12px;\">Sin vehiculos activos en el mapa.</span>';");
        out.println("      } else if (d.coches.length <= 16) {");
        out.println("        var tags = d.coches.map(function(co) {");
        out.println("          var pDot = co.parado ? '<span class=\"tag-wait\" title=\"Esperando\"></span>' : '';");
        out.println("          return '<span class=\"tag-coche\">' + pDot + '<span class=\"tag-id\">#' + co.id + '</span> ' + co.tramo + ' &rarr; <span class=\"tag-dest\">' + co.destino + '</span></span>';");
        out.println("        }).join('');");
        out.println("        lc.innerHTML = '<div class=\"lista-titulo\">Vehiculos en circulacion (' + d.coches.length + ')</div><div class=\"grid-coches\">' + tags + '</div>';");
        out.println("      } else {");
        out.println("        var porDest = {}; d.coches.forEach(function(co){ porDest[co.destino] = (porDest[co.destino] || 0) + 1; });");
        out.println("        var resumenTags = ['C2','C3','C4','C5','C6'].filter(function(x){ return porDest[x]; }).map(function(x){");
        out.println("          return '<span class=\"tag-coche\">Destino <span class=\"tag-dest\">' + x + '</span>: ' + porDest[x] + '</span>';");
        out.println("        }).join('');");
        out.println("        lc.innerHTML = '<div class=\"lista-titulo\">Vehiculos en circulacion (' + d.coches.length + ')</div><div class=\"grid-coches\">' + resumenTags + '</div>';");
        out.println("      }");
        out.println("    }).catch(function(){}).finally(function(){");
        out.println("      peticionEnCurso = false;");
        out.println("      setTimeout(actualizarTodo, 80);");
        out.println("    });");
        out.println("  }");

        out.println("  var ultimoTs = performance.now();");
        out.println("  function animarSuave(ahora) {");
        out.println("    var dt = Math.min(0.05, (ahora - ultimoTs) / 1000.0);");
        out.println("    ultimoTs = ahora;");
        out.println("    var factor = Math.min(1.0, dt * 15.0);");
        out.println("    for (var idKey in estadoCoches) {");
        out.println("      var s = estadoCoches[idKey];");
        out.println("      s.x += (s.tx - s.x) * factor; s.y += (s.ty - s.y) * factor;");
        out.println("      elemsCoches[idKey].setAttribute('transform', 'translate(' + s.x.toFixed(1) + ',' + s.y.toFixed(1) + ')');");
        out.println("    }");
        out.println("    requestAnimationFrame(animarSuave);");
        out.println("  }");

        out.println("  actualizarTodo();");
        out.println("  requestAnimationFrame(animarSuave);");
        out.println("})();");
        out.println("</script>");
    }

    private String construirJsonEstado() {
        if (System.currentTimeMillis() - ultimoResumenMs > 400L) {
            refrescarResumenCache();
        }

        String crucesAtascados;
        String caminosM3;
        String caminosM4;
        String rutaActual;
        List<String> tramosRutaLista;
        List<String[]> filasTramos;
        Set<String> verdes;
        synchronized (lockResumen) {
            crucesAtascados = cachedCrucesAtascados;
            caminosM3 = cachedCaminosM3;
            caminosM4 = cachedCaminosM4;
            rutaActual = cachedRutaActual;
            tramosRutaLista = new ArrayList<>(cachedTramosRuta);
            filasTramos = cachedFilasTramos;
            verdes = cachedVerdes;
        }

        int totalActivos;
        List<String> jsonCoches = new ArrayList<>();
        synchronized (listaCoches) {
            sincronizarEstadosCoches();
            totalActivos = listaCoches.size();
            for (Coche c : listaCoches) {
                EstadoVisual ev = obtenerOCrearEstado(c, c.getTramoActual());
                jsonCoches.add(String.format(Locale.US,
                        "{\"id\":%d,\"tramo\":\"%s\",\"destino\":\"%s\",\"prog\":%.3f,\"parado\":%s}",
                        ev.id, escaparJson(ev.tramoVisual), escaparJson(ev.destino),
                        ev.progreso, ev.parado));
            }
            for (EstadoVisual s : salientes) {
                jsonCoches.add(String.format(Locale.US,
                        "{\"id\":%d,\"tramo\":\"%s\",\"destino\":\"%s\",\"prog\":%.3f,\"parado\":%s}",
                        s.id, escaparJson(s.tramoVisual), escaparJson(s.destino),
                        s.progreso, s.parado));
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"modoAutomatico\":").append(modoAutomatico).append(",");
        sb.append("\"pausado\":").append(pausado).append(",");
        sb.append("\"velocidadMs\":").append(velocidadMs).append(",");
        sb.append("\"ultimoAviso\":\"").append(escaparJson(ultimoAviso)).append("\",");
        sb.append("\"totalCoches\":").append(totalActivos).append(",");
        sb.append("\"crucesAtascados\":\"").append(escaparJson(crucesAtascados)).append("\",");
        sb.append("\"caminosM3\":\"").append(escaparJson(caminosM3)).append("\",");
        sb.append("\"caminosM4\":\"").append(escaparJson(caminosM4)).append("\",");
        sb.append("\"rutaActual\":\"").append(escaparJson(rutaActual)).append("\",");

        sb.append("\"tramosRuta\":[");
        for (int i = 0; i < tramosRutaLista.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(escaparJson(tramosRutaLista.get(i))).append("\"");
        }
        sb.append("],\"tramos\":[");
        for (int i = 0; i < filasTramos.size(); i++) {
            String[] f = filasTramos.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"nombre\":\"").append(escaparJson(f[0])).append("\",");
            sb.append("\"reales\":").append(parseIntSeguro(f[1])).append(",");
            sb.append("\"udp\":").append(parseIntSeguro(f[2])).append(",");
            sb.append("\"bonus\":").append(parseIntSeguro(f[3])).append(",");
            sb.append("\"verde\":").append(verdes.contains(f[0])).append("}");
        }
        sb.append("],\"coches\":[");
        for (int i = 0; i < jsonCoches.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(jsonCoches.get(i));
        }
        sb.append("]}");
        return sb.toString();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String accion = request.getParameter("accion");
        if (accion == null) accion = "";

        if ("atasco".equals(accion)) {
            String cruce = request.getParameter("cruce");
            if (cruce != null) {
                cruce = cruce.trim().toUpperCase();
                if (cruce.matches("C[1-6]")) {
                    simulacion.cambiarAtasco(cruce);
                    ultimoAviso = "Cambiado atasco en " + cruce + ".";
                }
            }
        } else if ("velocidad".equals(accion)) {
            int ms = parseIntSeguro(request.getParameter("ms"));
            if (ms == 800 || ms == 1500) {
                velocidadMs = ms;
                ultimoAviso = ms == 800 ? "Velocidad cambiada a 0,8 s/turno." : "Velocidad cambiada a 1,5 s/turno.";
            }
        } else if ("modo".equals(accion)) {
            String val = request.getParameter("valor");
            if ("manual".equals(val)) {
                modoAutomatico = false;
                synchronized (listaCoches) {
                    listaCoches.clear();
                    estadosVisuales.clear();
                    salientes.clear();
                }
                ultimoAviso = "Modo manual: mapa vacio para lanzar coches.";
            } else if ("auto".equals(val)) {
                modoAutomatico = true;
                synchronized (listaCoches) {
                    while (listaCoches.size() > DENSIDAD_AUTO) {
                        Coche quitado = listaCoches.remove(listaCoches.size() - 1);
                        estadosVisuales.remove(quitado);
                    }
                    while (listaCoches.size() < DENSIDAD_AUTO) {
                        String ent = ENTRADAS_VALIDAS[azar.nextInt(ENTRADAS_VALIDAS.length)];
                        List<String> dests = destinosAlcanzables(ent);
                        String dst = dests.get(azar.nextInt(dests.size()));
                        Coche nuevo = new Coche(ent, dst);
                        listaCoches.add(nuevo);
                        estadosVisuales.put(nuevo, new EstadoVisual(siguienteIdCoche++, ent, dst, 0.02));
                    }
                }
                ultimoAviso = "Modo automatico (12 coches).";
            }
        } else if ("pausa".equals(accion)) {
            pausado = !pausado;
            ultimoAviso = pausado ? "Simulacion pausada." : "Simulacion reanudada.";
        } else if ("anadir".equals(accion)) {
            manejarAnadirCoches(request);
        }

        refrescarResumenCache();
        response.sendRedirect("panel");
    }

    private void manejarAnadirCoches(HttpServletRequest request) {
        String entrada = request.getParameter("entrada");
        String destino = request.getParameter("destino");
        int cantidad = parseIntSeguro(request.getParameter("cantidad"));

        boolean entradaValida = false;
        if (entrada != null) {
            for (String e : ENTRADAS_VALIDAS) {
                if (e.equals(entrada)) {
                    entradaValida = true;
                    break;
                }
            }
        }
        if (!entradaValida) {
            ultimoAviso = "Entrada no valida.";
            return;
        }
        cantidad = Math.max(1, Math.min(5, cantidad));

        List<String> alcanzables = destinosAlcanzables(entrada);
        boolean destinoAleatorio = (destino == null || "AUTO".equalsIgnoreCase(destino));
        if (!destinoAleatorio && !alcanzables.contains(destino)) {
            ultimoAviso = "No hay camino dirigido desde " + entrada + " hasta " + destino
                    + ". Validos: " + alcanzables;
            return;
        }

        int anadidos = 0;
        synchronized (listaCoches) {
            int actuales = contarCochesEnTramo(entrada);
            int aCrear = Math.min(cantidad, Math.max(0, SimulacionTrafico.CAPACIDAD_TRAMO - actuales));
            for (int i = 0; i < aCrear; i++) {
                String dst = destinoAleatorio ? alcanzables.get(azar.nextInt(alcanzables.size())) : destino;
                Coche nuevo = new Coche(entrada, dst);
                listaCoches.add(nuevo);
                estadosVisuales.put(nuevo, new EstadoVisual(siguienteIdCoche++, entrada, dst, 0.02));
                anadidos++;
            }
        }

        if (anadidos == 0) {
            ultimoAviso = "El tramo " + entrada + " esta lleno (" + SimulacionTrafico.CAPACIDAD_TRAMO + ").";
        } else {
            ultimoAviso = "Anadidos " + anadidos + " coche(s) desde " + entrada
                    + (destinoAleatorio ? " (destino aleatorio)." : " hacia " + destino + ".");
        }
    }

    private Set<String> extraerTramosDeRuta(String rutaActual) {
        Set<String> tramos = new HashSet<>();
        if (rutaActual == null || rutaActual.isEmpty() || rutaActual.startsWith("Sin ruta")) {
            return tramos;
        }
        int idxParen = rutaActual.indexOf(" (");
        String soloNodos = idxParen > 0 ? rutaActual.substring(0, idxParen).trim() : rutaActual.trim();
        String[] nodos = soloNodos.split("\\s*->\\s*");
        for (int i = 0; i < nodos.length - 1; i++) {
            tramos.add(nodos[i].trim() + "-" + nodos[i + 1].trim());
        }
        return tramos;
    }

    private int parseIntSeguro(String s) {
        try {
            return Integer.parseInt(s != null ? s.trim() : "");
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public void destroy() {
        ejecutando = false;
        if (camaras != null) {
            for (CamaraCruce cam : camaras) {
                if (cam != null) cam.detener();
            }
        }
        if (hiloTrafico != null) hiloTrafico.interrupt();
        if (hiloFisica != null) hiloFisica.interrupt();
        if (hilosCamaras != null) {
            for (Thread h : hilosCamaras) {
                if (h != null) h.interrupt();
            }
        }
    }

    private String escaparHtml(String texto) {
        if (texto == null) return "";
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String escaparJson(String texto) {
        if (texto == null) return "";
        return texto.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
