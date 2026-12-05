"""Análisis comparativo del piloto sintético con la línea base (EDT 5.3.2).

Necesita los registros del piloto y lo que midió el sistema:

  python docs/documentacion-investigativa/piloto/simular_piloto.py
  ./mvnw test -Dtest=MedicionPiloto
  python docs/documentacion-investigativa/piloto/analizar_piloto.py

Hace cuatro cosas:
  1. Completa el F-04 del piloto: tiempo humano (modelo KLM) + tiempo del servidor medido por MedicionPiloto + un
     margen fijo por página para la red y el dibujo en el celular.
  2. Compara PV, AG y TC con la línea base (Δ% del numeral 7.1.6) y revisa las metas y la hipótesis H1.
  3. Comprueba que el sistema da los mismos PV y AG que el instrumento (REQUISITOS §7).
  4. Repite la línea base y el piloto con 1 000 semillas distintas para ver qué tan típico es el resultado de una
     sola simulación de 14 días (robustez).

Escribe en datos/ los CSV del análisis y en figuras/ las figuras PL-01 a PL-04 (SVG y PNG).
"""

import csv
import datetime as dt
import math
import os
import random
import statistics
import sys
from decimal import Decimal

sys.stdout.reconfigure(encoding="utf-8")
CARPETA = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, CARPETA)
import simular_piloto as sp  # noqa: E402

lb = sp.lb
gd = lb.gd
gd.CARPETA = os.path.join(CARPETA, "figuras")
DATOS = sp.DATOS
DATOS_LB = os.path.join(sp.LINEA_BASE, "datos")

RED_Y_PANTALLA = 1.0  # s por página: red del celular y dibujo de la página. Supuesto conservador, no medido.
REPLICAS = 1000
SEMILLA_REPLICAS = 20261214
META_PV = Decimal(30)  # reducción mínima en %
META_AG = Decimal(40)
META_TC = 30  # segundos

TINTA, TINTA_2, REJILLA, EJE = lb.TINTA, lb.TINTA_2, lb.REJILLA, lb.EJE
BASE, PILOTO = lb.SERIE[1], lb.SERIE[0]  # naranja: antes del sistema; azul: con el sistema


# ------------------------------------------------------------------ utilidades


def leer(carpeta, nombre):
    with open(os.path.join(carpeta, nombre), encoding="utf-8-sig") as f:
        return list(csv.DictReader(f, delimiter=";"))


def numero(texto):
    return Decimal(texto.replace(",", "."))


def delta(base, piloto):
    """Numeral 7.1.6: (línea base − piloto) ÷ línea base × 100, un decimal. None si la base es cero."""
    if not base:
        return None
    return lb.redondear(Decimal(base - piloto) * 100 / Decimal(base))


def mediana(valores):
    return statistics.median(valores)


def percentil(valores, p):
    return statistics.quantiles(valores, n=100, method="inclusive")[p - 1]


def escribir(nombre, encabezado, filas):
    sp.escribir_csv(nombre, encabezado, filas)


def si_no(v):
    return "sí" if v else "no"


# ------------------------------------------------------------------ 1. F-04 del piloto


def cronometraje_piloto():
    humanos = leer(DATOS, "F04_tiempos_humanos_klm.csv")
    servidor = leer(DATOS, "sistema_tiempo_de_respuesta.csv")
    filas = []
    for h, s in zip(humanos, servidor):
        assert h["n"] == s["n"] and h["texto_buscado"] == s["texto_buscado"]
        paginas = 1 + int(h["busquedas"])
        humano = float(numero(h["tiempo_humano_s"]))
        srv = float(numero(s["servidor_ms"])) / 1000
        red = RED_Y_PANTALLA * paginas
        filas.append(dict(n=int(h["n"]), fecha=h["fecha"], hora=h["hora"], usuario=h["usuario"],
                          repeticion=h["repeticion"], tarea=h["tarea"], producto=h["producto"],
                          busquedas=int(h["busquedas"]), humano=humano, servidor=srv, red=red,
                          total=humano + srv + red, verificada=h["cantidad_verificada"]))
    escribir("F04_cronometraje_piloto.csv",
             ["n", "fecha", "hora", "usuario", "repeticion", "tarea", "producto", "busquedas", "tiempo_humano_klm_s",
              "tiempo_servidor_s", "red_y_pantalla_s", "tiempo_s", "cantidad_mostrada"],
             [[f["n"], f["fecha"], f["hora"], f["usuario"], f["repeticion"], f["tarea"], f["producto"], f["busquedas"],
               lb.num(f["humano"]), lb.num(f["servidor"], 3), lb.num(f["red"]), lb.num(f["total"]), f["verificada"]]
              for f in filas])
    return filas


# ------------------------------------------------------------------ 2. comparación


def indicadores_linea_base():
    filas = leer(DATOS_LB, "indicadores_linea_base.csv")
    semanas = [dict(pv=numero(f["pv_pct"]), episodios=int(f["episodios_de_agotamiento_con_demanda_no_atendida"]),
                    vencidas=int(f["unidades_dadas_de_baja_por_vencimiento"]),
                    disponibles=int(f["unidades_disponibles"])) for f in filas[:2]]
    total = filas[2]
    periodo = dict(pv=numero(total["pv_pct"]), episodios=int(total["episodios_de_agotamiento_con_demanda_no_atendida"]),
                   ag=numero(total["ag_por_semana"]), vencidas=int(total["unidades_dadas_de_baja_por_vencimiento"]),
                   disponibles=int(total["unidades_disponibles"]))
    tiempos = [int(f["tiempo_s"]) for f in leer(DATOS_LB, "F04_cronometraje_de_consultas.csv")]
    return semanas, periodo, tiempos


def indicadores_del_sistema():
    """Lo que entregó el sistema en el CSV de Reportes → Indicadores (la medición oficial del piloto)."""
    filas = leer(DATOS, "sistema_indicadores.csv")
    semanas = [dict(pv=numero(f["PV (%)"]), episodios=int(f["Agotamientos de alta rotación con solicitudes no atendidas"]),
                    vencidas=int(f["Unidades dadas de baja por vencimiento"]),
                    disponibles=int(f["Unidades disponibles"])) for f in filas if f["Periodo"] == "Semana"]
    total = next(f for f in filas if f["Periodo"] == "Periodo completo")
    periodo = dict(pv=numero(total["PV (%)"]),
                   episodios=int(total["Agotamientos de alta rotación con solicitudes no atendidas"]),
                   ag=numero(total["AG (episodios por semana)"]), vencidas=int(total["Unidades dadas de baja por vencimiento"]),
                   disponibles=int(total["Unidades disponibles"]))
    reduccion = next(f for f in filas if f["Periodo"].startswith("Reducción"))
    return semanas, periodo, dict(pv=numero(reduccion["PV (%)"]), ag=numero(reduccion["AG (episodios por semana)"]))


def indicadores_del_instrumento():
    """PV y AG calculados a mano con los formatos F-01, F-02 y F-03 del piloto, sin pasar por el sistema."""
    f01 = leer(DATOS, "F01_registro_de_inventario.csv")
    f02 = leer(DATOS, "F02_bajas_por_vencimiento.csv")
    f03 = leer(DATOS, "F03_bitacora_de_agotamientos.csv")
    fecha = lambda t: dt.datetime.strptime(t, "%d/%m/%Y").date()  # noqa: E731
    resultado = []
    for desde, hasta in ((sp.INICIO, sp.INICIO + dt.timedelta(days=6)),
                         (sp.INICIO + dt.timedelta(days=7), sp.INICIO + dt.timedelta(days=13)),
                         (sp.INICIO, sp.INICIO + dt.timedelta(days=13))):
        perecederos = [f for f in f01 if f["perecedero"] == "sí" and desde <= fecha(f["fecha"]) <= hasta]
        inicial = sum(int(f["vendible_al_abrir"]) for f in perecederos if fecha(f["fecha"]) == desde)
        entradas = sum(int(f["entradas"]) for f in perecederos)
        vencidas = sum(int(b["unidades"]) for b in f02 if desde <= fecha(b["fecha"]) <= hasta)
        episodios = sum(1 for e in f03 if e["cuenta_para_ag"] == "sí" and desde <= fecha(e["inicio"][:10]) <= hasta)
        dias = (hasta - desde).days + 1
        resultado.append(dict(pv=lb.redondear(Decimal(100 * vencidas) / Decimal(inicial + entradas)),
                              episodios=episodios, ag=lb.redondear(Decimal(episodios * 7) / Decimal(dias)),
                              vencidas=vencidas, disponibles=inicial + entradas))
    return resultado


def comparar(base_semanas, base, base_tc, sis_semanas, sis, tc):
    tc_base = mediana(base_tc)
    tc_piloto = mediana([f["total"] for f in tc])
    filas = []
    for i in range(2):
        filas.append(["PV", f"Semana {i + 1}", base_semanas[i]["pv"], sis_semanas[i]["pv"],
                      delta(base_semanas[i]["pv"], sis_semanas[i]["pv"]), "", ""])
    filas.append(["PV", "14 días", base["pv"], sis["pv"], delta(base["pv"], sis["pv"]), "reducción ≥ 30 %",
                  delta(base["pv"], sis["pv"]) >= META_PV])
    for i in range(2):
        filas.append(["AG", f"Semana {i + 1}", base_semanas[i]["episodios"], sis_semanas[i]["episodios"],
                      delta(base_semanas[i]["episodios"], sis_semanas[i]["episodios"]), "", ""])
    filas.append(["AG", "14 días", base["ag"], sis["ag"], delta(base["ag"], sis["ag"]), "reducción ≥ 40 %",
                  delta(base["ag"], sis["ag"]) >= META_AG])
    filas.append(["TC", "15 consultas (mediana)", Decimal(str(tc_base)), lb.redondear(tc_piloto),
                  delta(Decimal(str(tc_base)), Decimal(str(tc_piloto))), "mediana < 30 s", tc_piloto < META_TC])
    escribir("comparacion_indicadores.csv",
             ["indicador", "periodo", "linea_base", "piloto", "delta_pct", "meta", "cumple_meta"],
             [[f[0], f[1], lb.num(f[2]) if not isinstance(f[2], int) else f[2],
               lb.num(f[3]) if not isinstance(f[3], int) else f[3], lb.num(f[4]) if f[4] is not None else "",
               f[5], si_no(f[6]) if f[6] != "" else ""] for f in filas])
    return filas, tc_base, tc_piloto


# ------------------------------------------------------------------ 4. robustez


def replicas(alta, tc_servidor_pagina):
    rng_semillas = random.Random(SEMILLA_REPLICAS)
    fin_base = lb.INICIO + dt.timedelta(days=lb.DIAS - 1)
    fin_piloto = sp.FIN_MEDICION - dt.timedelta(days=1)
    filas = []
    for r in range(REPLICAS):
        rng = random.Random(rng_semillas.getrandbits(32))
        prod, conteo, bajas, eventos, fotos = lb.simular(rng)
        tc_b = mediana(t["segundos"] for t in lb.simular_cronometraje(rng, prod, fotos))
        pv_b = lb.pv_instrumento(conteo, bajas, lb.INICIO, fin_base)["pv"]
        ag_b = lb.redondear(Decimal(len(lb.episodios(eventos, alta, lb.INICIO, fin_base))) / 2)

        rng = random.Random(rng_semillas.getrandbits(32))
        prod, conteo, bajas, eventos, fotos, _ = sp.simular(rng, alta)
        humanos = sp.simular_cronometraje(rng, prod, fotos)
        tc_p = mediana(h["humano"] + (1 + h["busquedas"]) * (tc_servidor_pagina + RED_Y_PANTALLA) for h in humanos)
        pv_p = lb.pv_instrumento(conteo, bajas, sp.INICIO, fin_piloto)["pv"]
        ag_p = lb.redondear(Decimal(len(lb.episodios(eventos, alta, sp.INICIO, fin_piloto))) / 2)
        filas.append(dict(replica=r + 1, pv_base=pv_b, pv_piloto=pv_p, delta_pv=delta(pv_b, pv_p), ag_base=ag_b,
                          ag_piloto=ag_p, delta_ag=delta(ag_b, ag_p), tc_base=tc_b, tc_piloto=tc_p))
    escribir("robustez_replicas.csv",
             ["replica", "pv_base", "pv_piloto", "delta_pv_pct", "ag_base", "ag_piloto", "delta_ag_pct", "tc_base_s",
              "tc_piloto_s"],
             [[f["replica"], lb.num(f["pv_base"]), lb.num(f["pv_piloto"]), lb.num(f["delta_pv"]),
               lb.num(f["ag_base"]), lb.num(f["ag_piloto"]),
               lb.num(f["delta_ag"]) if f["delta_ag"] is not None else "base en cero",
               lb.num(f["tc_base"]), lb.num(f["tc_piloto"])] for f in filas])

    def resumen(clave):
        valores = [float(f[clave]) for f in filas if f[clave] is not None]
        return dict(mediana=mediana(valores), p5=percentil(valores, 5), p95=percentil(valores, 95))

    proporcion = lambda cond: 100 * sum(1 for f in filas if cond(f)) / len(filas)  # noqa: E731
    cumple_pv = lambda f: f["delta_pv"] is not None and f["delta_pv"] >= META_PV  # noqa: E731
    cumple_ag = lambda f: f["delta_ag"] is not None and f["delta_ag"] >= META_AG  # noqa: E731
    bajan = lambda f: f["pv_piloto"] < f["pv_base"] and f["ag_piloto"] < f["ag_base"] and f["tc_piloto"] < f["tc_base"]  # noqa: E731
    datos = {clave: resumen(clave) for clave in
             ("pv_base", "pv_piloto", "delta_pv", "ag_base", "ag_piloto", "delta_ag", "tc_base", "tc_piloto")}
    datos["proporciones"] = dict(
        cumple_pv=proporcion(cumple_pv), cumple_ag=proporcion(cumple_ag),
        cumple_tc=proporcion(lambda f: f["tc_piloto"] < META_TC),
        bajan_los_tres=proporcion(bajan),
        cumple_las_tres_metas=proporcion(lambda f: cumple_pv(f) and cumple_ag(f) and f["tc_piloto"] < META_TC),
        ag_base_cero=proporcion(lambda f: f["delta_ag"] is None),
        pv_base_menor_o_igual_al_medido=proporcion(lambda f: f["pv_base"] <= Decimal("4.8")))
    filas_resumen = [[k, lb.num(v["mediana"]), lb.num(v["p5"]), lb.num(v["p95"])]
                     for k, v in datos.items() if k != "proporciones"]
    escribir("robustez_resumen.csv", ["medida", "mediana", "percentil_5", "percentil_95"],
             filas_resumen + [[f"pct_replicas_{k}", lb.num(v), "", ""] for k, v in datos["proporciones"].items()])
    return filas, datos


# ------------------------------------------------------------------ figuras


def barra_v(s, x, y_base, ancho, alto, color, radio=4):
    if alto <= 0:
        s.linea([(x, y_base), (x + ancho, y_base)], color, 2)
        return
    r = min(radio, ancho / 2, alto)
    y = y_base - alto
    s.ruta(f"M{x},{y_base} V{y + r} Q{x},{y} {x + r},{y} H{x + ancho - r} Q{x + ancho},{y} {x + ancho},{y + r} "
           f"V{y_base} Z", color, "none", 0)


def leyenda(s, y, x=20):
    x = lb.muestra(s, x, y, BASE, "Línea base, sin el sistema (21/09 a 04/10/2026)")
    lb.muestra(s, x, y, PILOTO, "Piloto, con el sistema (30/11 a 13/12/2026)")


def panel(s, x0, ancho, top, alto, titulo, unidad, grupos, maximo, paso, meta, texto_meta, formato):
    """Un indicador: grupos de dos barras (línea base y piloto) sobre su propio eje."""
    abajo = top + alto
    escala = lambda v: alto * float(v) / maximo  # noqa: E731
    s.texto(x0, top - 52, titulo, 14, ancla="start", peso="600", color=TINTA)
    s.texto(x0, top - 34, unidad, 11.5, ancla="start", color=TINTA_2)
    s.linea([(x0, top - 20), (x0 + 22, top - 20)], TINTA, 1.5, guiones="6 4")
    s.texto(x0 + 28, top - 16, texto_meta, 11.5, ancla="start", color=TINTA)
    for v in range(0, maximo + 1, paso):
        y = abajo - escala(v)
        s.linea([(x0 + 34, y), (x0 + ancho, y)], REJILLA, 1)
        s.texto(x0 + 28, y + 4, str(v), 11, ancla="end", color=TINTA_2)
    zona = (ancho - 44) / len(grupos)
    for i, (etiqueta, base, piloto, nota) in enumerate(grupos):
        cx = x0 + 44 + zona * i + zona / 2
        barra = min(34, zona / 2 - 8)
        for k, (valor, color) in enumerate(((base, BASE), (piloto, PILOTO))):
            x = cx - barra - 2 + k * (barra + 4)
            barra_v(s, x, abajo, barra, escala(valor), color)
            s.texto(x + barra / 2, abajo - escala(valor) - 6, formato(valor), 11.5, peso="600", color=TINTA)
        s.lineas(cx, abajo + 18, etiqueta.split("\n"), 11.5, color=TINTA)
        if nota:
            s.texto(cx, abajo + 52, nota, 11.5, peso="600", color=TINTA)
    y = abajo - escala(meta)
    s.linea([(x0 + 34, y), (x0 + ancho, y)], TINTA, 1.5, guiones="6 4")
    s.linea([(x0 + 34, abajo), (x0 + ancho, abajo)], EJE, 1)


def figura_indicadores(base_semanas, base, base_tc, sis_semanas, sis, tc_piloto):
    s = gd.Svg(1000, 490, "PV, AG y TC: línea base y piloto")
    leyenda(s, 24)
    pct = lambda v: lb.num(v)  # noqa: E731
    d = lambda b, p: f"Δ {lb.num(delta(b, p))} %"  # noqa: E731
    panel(s, 20, 400, 128, 250, "PV: pérdidas por vencimiento", "% de las unidades disponibles de perecederos",
          [("Semana 1", base_semanas[0]["pv"], sis_semanas[0]["pv"], ""),
           ("Semana 2", base_semanas[1]["pv"], sis_semanas[1]["pv"], ""),
           ("14 días", base["pv"], sis["pv"], d(base["pv"], sis["pv"]))],
          8, 2, Decimal("3.36"), "Meta: PV ≤ 3,3 % (reducir 30 %)", pct)
    panel(s, 450, 300, 128, 250, "AG: agotamientos", "Episodios por semana, alta rotación",
          [("Semana 1", base_semanas[0]["episodios"], sis_semanas[0]["episodios"], ""),
           ("Semana 2", base_semanas[1]["episodios"], sis_semanas[1]["episodios"], ""),
           ("14 días", base["ag"], sis["ag"], d(base["ag"], sis["ag"]))],
          6, 1, Decimal("1.8"), "Meta: AG ≤ 1,8 (reducir 40 %)", pct)
    panel(s, 780, 200, 128, 250, "TC: consulta", "Mediana en segundos",
          [("15 consultas", Decimal(str(mediana(base_tc))), Decimal(str(round(tc_piloto, 1))),
            d(Decimal(str(mediana(base_tc))), Decimal(str(tc_piloto))))],
          100, 20, Decimal(META_TC), "Meta: menos de 30 s", lambda v: lb.num(v, 0) if float(v) >= 20 else lb.num(v))
    s.texto(20, 475, "Datos sintéticos generados para el estudio. PV y AG del piloto calculados por el sistema "
                     "(Reportes → Indicadores); semanas de lunes a domingo.", 11.5, ancla="start", color=TINTA_2)
    s.guardar("PL-01-indicadores-linea-base-y-piloto")


def figura_consultas(base_tc, tc):
    filas = (("Línea base", "contar en el estante o la bodega", [float(t) for t in base_tc], BASE),
             ("Piloto", "buscar en «Existencias»", [f["total"] for f in tc], PILOTO))
    top, alto_fila = 96, 90
    s = gd.Svg(1000, top + len(filas) * alto_fila + 70, "Tiempo de consulta de existencias: línea base y piloto")
    x0, x1 = 260, 960
    maximo = math.ceil(max(max(f[2]) for f in filas) / 60) * 60
    escala = lambda v: x0 + (x1 - x0) * v / maximo  # noqa: E731
    abajo = top + len(filas) * alto_fila
    leyenda(s, 24)
    for v in range(0, maximo + 1, 30):
        s.linea([(escala(v), top - 10), (escala(v), abajo)], REJILLA, 1)
        s.texto(escala(v), abajo + 18, f"{v} s", 11.5, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 42, "Segundos hasta tener la cantidad (cada punto es una de las 15 consultas)", 12,
            color=TINTA_2)
    s.linea([(escala(META_TC), top - 40), (escala(META_TC), abajo)], TINTA, 1.5, guiones="6 4")
    s.texto(escala(META_TC) + 6, top - 30, "Meta: menos de 30 s", 12, ancla="start", color=TINTA)
    for i, (nombre, como, tiempos, color) in enumerate(filas):
        y = top + i * alto_fila
        centro = y + alto_fila / 2
        s.texto(x0 - 14, centro - 3, nombre, 13, ancla="end", peso="600", color=TINTA)
        s.texto(x0 - 14, centro + 14, como, 11, ancla="end", color=TINTA_2)
        orden = sorted(tiempos)
        for k, t in enumerate(orden):
            desplazamiento = ((k % 3) - 1) * 12
            lb.punto(s, escala(t), centro + desplazamiento, color)
        m = mediana(tiempos)
        s.linea([(escala(m), centro - 26), (escala(m), centro + 26)], TINTA, 2)
        s.texto(x0 - 14, centro + 32, f"mediana (│): {lb.num(m, 0 if m >= 20 else 1)} s", 12, ancla="end",
                peso="600", color=TINTA)
        if i:
            s.linea([(20, y), (980, y)], REJILLA, 1)
    s.linea([(x0, top - 10), (x0, abajo)], EJE, 1)
    s.guardar("PL-02-tiempo-de-consulta")


def figura_bajas(prod):
    def por_producto(filas, clave):
        total = {}
        for f in filas:
            total[f["codigo"]] = total.get(f["codigo"], 0) + int(f[clave])
        return total
    base = por_producto(leer(DATOS_LB, "F02_bajas_por_vencimiento.csv"), "unidades")
    piloto = por_producto(leer(DATOS, "F02_bajas_por_vencimiento.csv"), "unidades")
    codigos = sorted(set(base) | set(piloto), key=lambda c: (-(base.get(c, 0) + piloto.get(c, 0)), prod[c]["nombre"]))
    alto_fila, top = 46, 70
    s = gd.Svg(1000, top + len(codigos) * alto_fila + 64, "Unidades dadas de baja por vencimiento: línea base y piloto")
    x0, x1 = 250, 900
    maximo = max(max(base.values()), max(piloto.values()))
    paso = 5 if maximo <= 40 else 10
    maximo = math.ceil(maximo / paso) * paso
    escala = lambda v: x0 + (x1 - x0) * v / maximo  # noqa: E731
    leyenda(s, 24)
    abajo = top + len(codigos) * alto_fila
    for v in range(0, maximo + 1, paso):
        s.linea([(escala(v), top - 6), (escala(v), abajo)], REJILLA, 1)
        s.texto(escala(v), abajo + 18, str(v), 11.5, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 42, "Unidades dadas de baja por vencimiento en los 14 días (unidad de venta de cada "
                                       "producto)", 12, color=TINTA_2)
    for i, c in enumerate(codigos):
        y = top + i * alto_fila
        s.texto(x0 - 12, y + 24, f"{prod[c]['nombre']} ({prod[c]['unidad'].lower()})", 12.5, ancla="end", color=TINTA)
        for k, (valor, color) in enumerate(((base.get(c, 0), BASE), (piloto.get(c, 0), PILOTO))):
            yb = y + 6 + k * 18
            if valor:
                lb.barra_h(s, x0, escala(valor), yb, 16, color)
            s.texto(escala(valor) + 6, yb + 12.5, str(valor), 11.5, ancla="start", color=TINTA)
    s.linea([(x0, top - 6), (x0, abajo)], EJE, 1)
    s.guardar("PL-03-bajas-por-vencimiento")


def figura_robustez(filas, medido_pv, medido_ag, datos):
    s = gd.Svg(1000, 430, "Reducción de PV y AG en 1 000 repeticiones de la simulación")
    paneles = (("delta_pv", "Reducción de PV (%)", META_PV, medido_pv, datos["proporciones"]["cumple_pv"], 20, 0),
               ("delta_ag", "Reducción de AG (%)", META_AG, medido_ag, datos["proporciones"]["cumple_ag"], 470, 1))
    for clave, titulo, meta, medido, pct, x0, _ in paneles:
        valores = [max(-100.0, float(f[clave])) for f in filas if f[clave] is not None]  # ≤ −100 % va a la primera
        ancho, top, alto = 450, 90, 230
        minimo = -100
        clases = list(range(minimo, 101, 10))
        conteos = [sum(1 for v in valores if a <= v < a + 10 or (a == 90 and v == 100)) for a in clases[:-1]]
        maximo = max(conteos)
        maximo_eje = math.ceil(maximo / 50) * 50
        escala_x = lambda v: x0 + 40 + (ancho - 60) * (v - minimo) / 200  # noqa: E731
        escala_y = lambda n: alto * n / maximo_eje  # noqa: E731
        abajo = top + alto
        s.texto(x0, 30, titulo, 14, ancla="start", peso="600", color=TINTA)
        s.texto(x0, 50, f"Cumple la meta (≥ {lb.num(meta, 0)} %) en el {lb.num(pct, 0)} % de las repeticiones", 12,
                ancla="start", color=TINTA)
        for n in range(0, maximo_eje + 1, 50):
            y = abajo - escala_y(n)
            s.linea([(x0 + 40, y), (x0 + ancho - 20, y)], REJILLA, 1)
            s.texto(x0 + 34, y + 4, str(n), 11, ancla="end", color=TINTA_2)
        for a, n in zip(clases, conteos):
            xa, xb = escala_x(a) + 1, escala_x(a + 10) - 1
            color = PILOTO if a >= float(meta) else lb.NEUTRO
            barra_v(s, xa, abajo, xb - xa, escala_y(n), color, radio=3)
        for v in range(minimo, 101, 50):
            s.texto(escala_x(v), abajo + 18, f"{'≤ ' if v == minimo else ''}{v} %".replace("-", "−"), 11.5,
                    color=TINTA_2)
        s.texto(x0 + 40 + (ancho - 60) / 2, abajo + 40, "Reducción respecto a la línea base de la misma repetición",
                11.5, color=TINTA_2)
        # La etiqueta del valor menor va a la izquierda de su línea y la del mayor a la derecha: no se cruzan.
        xm = escala_x(float(meta))
        xv = escala_x(float(medido))
        izquierda = medido < meta
        s.linea([(xm, top - 22), (xm, abajo)], TINTA, 1.5, guiones="6 4")
        s.texto(xm + (6 if izquierda else -6), top - 26, "meta", 11, ancla="start" if izquierda else "end",
                color=TINTA)
        s.linea([(xv, top - 8), (xv, abajo)], TINTA, 2)
        s.texto(xv + (-6 if izquierda else 6), top - 12, f"medido: {lb.num(medido)} %", 11.5,
                ancla="end" if izquierda else "start", peso="600", color=TINTA)
        s.linea([(x0 + 40, abajo), (x0 + ancho - 20, abajo)], EJE, 1)
        s.texto(x0 + 6, top + alto / 2, "Repeticiones", 11, color=TINTA_2, girar=-90)
    s.texto(20, 410, "Cada repetición simula la línea base y el piloto con semillas nuevas (mismo modelo y supuestos). "
                     "Barras azules: repeticiones que cumplen la meta.", 11.5, ancla="start", color=TINTA_2)
    s.guardar("PL-04-robustez-de-la-reduccion")


# ------------------------------------------------------------------ principal


def main():
    alta = set(sp.leer_alta_rotacion())
    tc = cronometraje_piloto()
    base_semanas, base, base_tc = indicadores_linea_base()
    sis_semanas, sis, reduccion_sistema = indicadores_del_sistema()
    instrumento = indicadores_del_instrumento()
    filas, tc_base, tc_piloto = comparar(base_semanas, base, base_tc, sis_semanas, sis, tc)

    # 3. El sistema y el instrumento deben dar lo mismo (REQUISITOS §7).
    controles = []
    for nombre, a, b in (("PV semana 1 (%)", instrumento[0]["pv"], sis_semanas[0]["pv"]),
                         ("PV semana 2 (%)", instrumento[1]["pv"], sis_semanas[1]["pv"]),
                         ("PV 14 días (%)", instrumento[2]["pv"], sis["pv"]),
                         ("Unidades disponibles 14 días", instrumento[2]["disponibles"], sis["disponibles"]),
                         ("Unidades vencidas 14 días", instrumento[2]["vencidas"], sis["vencidas"]),
                         ("Episodios AG 14 días", instrumento[2]["episodios"], sis["episodios"]),
                         ("AG (episodios por semana)", instrumento[2]["ag"], sis["ag"]),
                         ("Δ PV (%)", delta(base["pv"], sis["pv"]), reduccion_sistema["pv"]),
                         ("Δ AG (%)", delta(base["ag"], sis["ag"]), reduccion_sistema["ag"])):
        controles.append([nombre, lb.num(a) if not isinstance(a, int) else a,
                          lb.num(b) if not isinstance(b, int) else b, si_no(Decimal(a) == Decimal(b))])
    escribir("sistema_vs_instrumento.csv", ["medida", "instrumento", "sistema", "coincide"], controles)

    servidor = leer(DATOS, "sistema_tiempo_de_respuesta.csv")
    paginas = sum(1 + int(f["busquedas"]) for f in servidor)
    servidor_pagina = sum(float(numero(f["servidor_ms"])) for f in servidor) / paginas / 1000
    rep, datos = replicas(alta, servidor_pagina)

    prod = {p[0]: dict(nombre=p[1], unidad=p[2]) for p in lb.PRODUCTOS}
    figura_indicadores(base_semanas, base, base_tc, sis_semanas, sis, tc_piloto)
    figura_consultas(base_tc, tc)
    figura_bajas(prod)
    figura_robustez(rep, delta(base["pv"], sis["pv"]), delta(base["ag"], sis["ag"]), datos)
    gd.exportar_png(["PL-01-indicadores-linea-base-y-piloto", "PL-02-tiempo-de-consulta", "PL-03-bajas-por-vencimiento",
                     "PL-04-robustez-de-la-reduccion"])

    print("Comparación (línea base -> piloto):")
    for f in filas:
        print(f"  {f[0]} {f[1]:<24} {f[2]} -> {f[3]}  Δ {f[4]} %  {f[5]} {si_no(f[6]) if f[6] != '' else ''}")
    print("Sistema frente a instrumento:")
    for c in controles:
        print(f"  {c[0]:<30} instrumento {c[1]:>6}  sistema {c[2]:>6}  coincide: {c[3]}")
    t = sorted(f["total"] for f in tc)
    print(f"TC piloto: mediana {tc_piloto:.1f} s (mín. {t[0]:.1f}, máx. {t[-1]:.1f}); servidor por página "
          f"{servidor_pagina * 1000:.1f} ms; humano mediana {mediana(f['humano'] for f in tc):.1f} s")
    print(f"Robustez ({REPLICAS} repeticiones):")
    for k, v in datos.items():
        print(f"  {k}: {v}")


if __name__ == "__main__":
    main()
