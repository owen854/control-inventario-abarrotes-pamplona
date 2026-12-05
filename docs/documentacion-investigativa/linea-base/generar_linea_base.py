"""Línea base sintética del proyecto (EDT 2.1.2, 2.2.1 y 2.2.2).

El proyecto es un escenario hipotético: no hay mediciones de campo. Este script simula los
14 días de la línea base en el proceso actual de la tienda (el del diagrama BPMN de la
documentación técnica) y diligencia los formatos del instrumento 2.2.1:

  F-01 registro de inventario            -> existencias, entradas, salidas y bajas por producto y día
  F-02 bajas por vencimiento             -> numerador de PV
  F-03 bitácora de agotamientos          -> AG
  F-04 cronometraje de consultas         -> TC

Con esos registros clasifica los productos por volumen de salidas (2.1.2) y calcula PV, AG
y TC con las fórmulas de la Tabla 7.1 del anteproyecto. También calcula PV y AG con la
fórmula que usaba el sistema antes del 04/12/2026, para dejar registro de en qué diferían.
Usa una semilla fija: cada ejecución produce exactamente los mismos datos.

Uso:  python docs/documentacion-investigativa/linea-base/generar_linea_base.py
"""

import csv
import datetime as dt
import math
import os
import random
import statistics
import sys
from decimal import ROUND_HALF_UP, Decimal

sys.stdout.reconfigure(encoding="utf-8")
CARPETA = os.path.dirname(os.path.abspath(__file__))
DATOS = os.path.join(CARPETA, "datos")

# Las figuras reutilizan el dibujo SVG y la exportación a PNG de la documentación técnica.
sys.path.insert(0, os.path.normpath(os.path.join(CARPETA, "..", "..", "documentacion-tecnica", "diagramas")))
import generar_diagramas as gd  # noqa: E402

gd.CARPETA = os.path.join(CARPETA, "figuras")

SEMILLA = 20260921
INICIO = dt.date(2026, 9, 21)  # lunes de la semana 3 del cronograma
DIAS = 14
SEMANAS = DIAS // 7
CALENTAMIENTO = 14  # días simulados antes de medir, para que las existencias iniciales sean realistas
CORTE_CLASE_A = 80.0  # criterio de Pareto: alta rotación = productos que suman hasta el 80 % del volumen de salidas
CORTE_CLASE_B = 95.0

# ------------------------------------------------------------------ escenario

# Catálogo activo de la tienda (el mismo de los datos de demostración del sistema).
# vida: días de vida útil al salir del proveedor (None = no perecedero).
# demanda: unidades de venta por día en promedio. empaque: el proveedor despacha en múltiplos de este valor.
PRODUCTOS = [
    # codigo, nombre, unidad, vida, demanda, precio, proveedor, empaque
    ("7709990000011", "Leche entera 1 L", "UND", 8, 26, 4200, "LAC", 6),
    ("7709990000028", "Yogur de fresa 1 L", "UND", 12, 2.2, 7500, "LAC", 6),
    ("7709990000035", "Queso campesino 500 g", "UND", 10, 2.0, 9800, "LAC", 4),
    ("7709990000042", "Huevos AA x 30", "UND", 20, 5, 16500, "AVI", 1),
    ("7709990000059", "Pan tajado 500 g", "UND", 5, 13, 5200, "PAN", 1),
    ("7709990000066", "Arepas de maíz x 10", "UND", 5, 3.5, 4500, "PAN", 5),
    ("7709990000073", "Arroz blanco", "KG", None, 13, 4000, "DIS", 1),
    ("7709990000080", "Fríjol bola roja", "LB", None, 3, 5800, "DIS", 1),
    ("7709990000097", "Azúcar", "KG", None, 4, 4200, "DIS", 1),
    ("7709990000103", "Aceite de girasol 1 L", "UND", None, 1.2, 12900, "DIS", 6),
    ("7709990000110", "Panela 500 g", "UND", None, 4, 3500, "DIS", 1),
    ("7709990000127", "Café molido 250 g", "UND", 150, 1.3, 9500, "DIS", 6),
    ("7709990000134", "Gaseosa cola 1,5 L", "UND", 120, 11, 5500, "BEB", 6),
    ("7709990000141", "Agua sin gas 600 ml", "UND", 300, 4.5, 1800, "BEB", 12),
    ("7709990000158", "Jabón de barra 300 g", "UND", None, 1.5, 3900, "DIS", 3),
    ("7709990000165", "Papel higiénico x 4", "UND", None, 1.5, 7800, "DIS", 6),
    ("7709990000172", "Salchichón 450 g", "UND", 20, 1.4, 8900, "DIS", 6),
    ("7709990000189", "Tomate chonto", "LB", 5, 6, 2500, "PLA", 1),
    ("7709990000196", "Cebolla cabezona", "LB", 14, 4, 2000, "PLA", 1),
]
PERECEDEROS = {p[0] for p in PRODUCTOS if p[3] is not None}

# Días de entrega por proveedor (0 = lunes). El pedido se hace al cierre del día anterior.
PROVEEDORES = {
    "LAC": ("Lácteos del Norte S.A.S.", {0, 2, 4}),
    "AVI": ("Avícola San Pedro", {1, 5}),
    "PAN": ("Panadería La Espiga", {0, 1, 2, 3, 4, 5}),
    "DIS": ("Distribuidora Santander de Abarrotes", {5}),
    "BEB": ("Bebidas del Oriente", {1, 4}),
    "PLA": ("Plaza de mercado (compra del propietario)", {2, 5}),
}

FACTOR_DIA = [0.90, 0.90, 0.95, 1.00, 1.15, 1.30, 1.10]  # lunes a domingo
HORAS = list(range(7, 21))  # la tienda atiende de 7:00 a 21:00
PESO_HORA = [1.3, 1.2, 0.9, 0.7, 0.8, 1.1, 0.9, 0.6, 0.6, 0.8, 1.2, 1.4, 1.3, 1.0]

P_SACA_EL_MAS_NUEVO = 0.8  # sin lote ni FEFO (D-03), se vende lo que está adelante: casi siempre lo último que llegó
P_DETECTA_VENCIDO = 0.85  # revisión semanal manual: algunos vencidos pasan desapercibidos (D-04)
VIDA_CORTA = 8  # pan, leche, arepas y tomate: el empleado los mira cada noche, sin registro de lotes
P_DETECTA_DIARIO = 0.6
# El propietario calcula la existencia a ojo y con el cuaderno (D-02): a veces cree que hay más de lo que hay
# (pide poco y el producto se agota) y a veces menos (pide de más y el perecedero se vence).
ERROR_PERCEPCION = (0.5, 1.5)
COBERTURA = 1.6  # pide más de lo que cree que se vende hasta la próxima entrega, "por si acaso"
VARIACION_DIARIA = 0.3  # la demanda de cada producto cambia de un día a otro (desviación logarítmica)
FRESCURA_AL_LLEGAR = (0.5, 0.9)  # fracción de la vida útil que le queda al lote cuando llega
P_OLVIDA = 0.15  # sin alerta de mínimos, a veces no revisa un producto al armar el pedido y no lo pide

# Cronometraje estandarizado (TC): las mismas cinco tareas para los tres usuarios, una repetición por día de
# medición. Mediana de referencia en segundos para el método actual (ir al sitio y contar, D-01).
TAREAS = [
    ("T1", "7709990000011", "Nevera y canastas de la bodega", 75),
    ("T2", "7709990000073", "Estante y bulto de la bodega (se pesa)", 115),
    ("T3", "7709990000042", "Estante", 35),
    ("T4", "7709990000127", "Estante, bodega y cuaderno", 95),
    ("T5", "7709990000189", "Canasta del exhibidor (se pesa)", 80),
]
USUARIOS = [("Propietario", 0.85), ("Empleado 1", 1.0), ("Empleado 2", 1.15)]  # factor de rapidez
DIAS_CRONOMETRAJE = [1, 3, 7, 9, 11]  # ma 22/09, ju 24/09, lu 28/09, mi 30/09 y vi 02/10
DISPERSION_TC = 0.3
P_PRIMERA_CORRECTA = 0.7

DIAS_SEMANA = ["lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"]
ABREV = ["lu", "ma", "mi", "ju", "vi", "sá", "do"]


# ------------------------------------------------------------------ utilidades


def poisson(rng, lam):
    if lam <= 0:
        return 0
    limite, k, p = math.exp(-lam), 0, 1.0
    while True:
        p *= rng.random()
        if p <= limite:
            return k
        k += 1


def redondear(valor):
    """Un decimal, mitad hacia arriba, como BigDecimal.setScale(1, HALF_UP) en ReporteService."""
    return Decimal(valor).quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)


def num(valor, decimales=1):
    """Número con coma decimal, como lo muestra el sistema."""
    if valor is None:
        return ""
    if isinstance(valor, int):
        return str(valor)
    return f"{float(valor):.{decimales}f}".replace(".", ",")


def escribir_csv(nombre, encabezado, filas):
    os.makedirs(DATOS, exist_ok=True)
    with open(os.path.join(DATOS, nombre), "w", encoding="utf-8-sig", newline="") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(encabezado)
        w.writerows(filas)


def dias_hasta_siguiente_entrega(dia, dias_entrega):
    for n in range(1, 8):
        if (dia + dt.timedelta(days=n)).weekday() in dias_entrega:
            return n
    return 7


def semana_de(fecha):
    return (fecha - INICIO).days // 7


def rango_semana(s):
    desde = INICIO + dt.timedelta(days=7 * s)
    return desde, desde + dt.timedelta(days=6)


# ------------------------------------------------------------------ simulación del proceso actual


def simular(rng):
    inicio_sim = INICIO - dt.timedelta(days=CALENTAMIENTO)
    fin_medicion = INICIO + dt.timedelta(days=DIAS)
    medir = lambda d: INICIO <= d < fin_medicion  # noqa: E731

    prod = {}
    for codigo, nombre, unidad, vida, demanda, precio, proveedor, empaque in PRODUCTOS:
        lote = dict(venc=None if vida is None else inicio_sim + dt.timedelta(days=round(vida * 0.6)),
                    cant=max(empaque, round(demanda * 4)), ingreso=dt.datetime.combine(inicio_sim, dt.time(6)),
                    frente=False)
        prod[codigo] = dict(codigo=codigo, nombre=nombre, unidad=unidad, vida=vida, demanda=demanda, precio=precio,
                            proveedor=proveedor, empaque=empaque, lotes=[lote], pedido=0)

    vendibles = lambda p, d: [l for l in p["lotes"] if l["cant"] > 0 and (l["venc"] is None or l["venc"] >= d)]  # noqa: E731
    fisica = lambda p: sum(l["cant"] for l in p["lotes"])  # noqa: E731

    conteo, bajas, eventos, fotos = [], [], [], {}
    abiertos = {}

    def abrir(codigo, momento):
        if codigo not in abiertos:
            abiertos[codigo] = dict(codigo=codigo, inicio=momento, fin=None, no_atendidas=0)

    def cerrar(codigo, momento):
        evento = abiertos.pop(codigo, None)
        if evento:
            evento["fin"] = momento
            eventos.append(evento)

    dia = inicio_sim
    while dia < fin_medicion:
        dow = dia.weekday()
        apertura = dt.datetime.combine(dia, dt.time(7))
        inicial = {c: fisica(p) for c, p in prod.items()}
        inicial_vendible = {c: sum(l["cant"] for l in vendibles(p, dia)) for c, p in prod.items()}
        entradas = {c: 0 for c in prod}
        salidas = {c: 0 for c in prod}
        vencidas = {c: 0 for c in prod}

        # Llega la mercancía pedida ayer (BPMN: A5 a A7).
        for c, p in prod.items():
            if p["pedido"] and dow in PROVEEDORES[p["proveedor"]][1]:
                venc = None
                if p["vida"]:
                    venc = dia + dt.timedelta(days=max(1, round(p["vida"] * rng.uniform(*FRESCURA_AL_LLEGAR))))
                p["lotes"].append(dict(venc=venc, cant=p["pedido"], ingreso=apertura, frente=False))
                entradas[c] = p["pedido"]
                p["pedido"] = 0
                cerrar(c, apertura)
        # Al abrir: si lo que queda está vencido, el producto amanece sin existencia vendible.
        for c, p in prod.items():
            if not vendibles(p, dia):
                abrir(c, apertura)

        # Ventas por hora (BPMN: B1 a B3). Cada cliente que pide un producto agotado es una solicitud no atendida.
        ruido = {c: rng.lognormvariate(-VARIACION_DIARIA ** 2 / 2, VARIACION_DIARIA) for c in prod}
        for i, hora in enumerate(HORAS):
            for c, p in prod.items():
                lam = p["demanda"] * ruido[c] * FACTOR_DIA[dow] * PESO_HORA[i] / sum(PESO_HORA)
                for minuto in sorted(rng.randrange(60) for _ in range(poisson(rng, lam))):
                    momento = dt.datetime.combine(dia, dt.time(hora, minuto))
                    disponibles = vendibles(p, dia)
                    if not disponibles:
                        abrir(c, momento)
                        abiertos[c]["no_atendidas"] += 1
                        continue
                    frente = [l for l in disponibles if l["frente"]]
                    if frente and rng.random() < 0.8:
                        lote = min(frente, key=lambda l: l["venc"])
                    elif rng.random() < P_SACA_EL_MAS_NUEVO:
                        lote = max(disponibles, key=lambda l: l["ingreso"])
                    else:
                        lote = min(disponibles, key=lambda l: (l["venc"] or dt.date.max, l["ingreso"]))
                    lote["cant"] -= 1
                    salidas[c] += 1
                    if not vendibles(p, dia):
                        abrir(c, momento)
            if medir(dia):
                fotos[(dia, hora)] = {c: sum(l["cant"] for l in vendibles(p, dia)) for c, p in prod.items()}

        # Vencidos que se retiran al cierre: los de vida corta cada noche (a simple vista) y todos el sábado en la
        # revisión semanal (BPMN: C1 a C4). Lo que no se ve sigue en el estante y cuenta como existencia (D-04).
        semanal = dow == 5
        for c, p in prod.items():
            if p["vida"] is None or not (semanal or p["vida"] <= VIDA_CORTA):
                continue
            for lote in p["lotes"]:
                if lote["cant"] <= 0:
                    continue
                if lote["venc"] < dia and rng.random() < (P_DETECTA_VENCIDO if semanal else P_DETECTA_DIARIO):
                    if medir(dia):
                        bajas.append(dict(fecha=dia, codigo=c, venc=lote["venc"], cantidad=lote["cant"],
                                          registro=dt.datetime.combine(dia, dt.time(20, 30)),
                                          revision="Revisión semanal" if semanal else "Revisión diaria",
                                          registra="Propietario" if semanal else "Empleado de turno"))
                    vencidas[c] += lote["cant"]
                    lote["cant"] = 0
                elif semanal and lote["venc"] >= dia and (lote["venc"] - dia).days <= 3:
                    lote["frente"] = True
        for p in prod.values():
            p["lotes"] = [l for l in p["lotes"] if l["cant"] > 0]

        # Al cierre, el propietario pide lo que cree que falta hasta la próxima entrega (BPMN: A1 a A4).
        manana = dia + dt.timedelta(days=1)
        for c, p in prod.items():
            dias_entrega = PROVEEDORES[p["proveedor"]][1]
            if manana.weekday() not in dias_entrega or rng.random() < P_OLVIDA:
                continue
            percibido = fisica(p) * rng.uniform(*ERROR_PERCEPCION)
            cobertura = dias_hasta_siguiente_entrega(manana, dias_entrega)
            objetivo = p["demanda"] * (sum(FACTOR_DIA) / 7) * cobertura * COBERTURA
            faltante = objetivo - percibido
            if faltante > 0:
                p["pedido"] = math.ceil(faltante / p["empaque"]) * p["empaque"]

        if medir(dia):
            for c in prod:
                conteo.append(dict(fecha=dia, codigo=c, inicial=inicial[c], vendible=inicial_vendible[c],
                                   entradas=entradas[c], salidas=salidas[c], vencidas=vencidas[c],
                                   final=fisica(prod[c])))
        dia += dt.timedelta(days=1)

    eventos.extend(abiertos.values())  # siguen abiertos al terminar la medición
    eventos = [e for e in eventos if INICIO <= e["inicio"].date() < fin_medicion]
    eventos.sort(key=lambda e: (e["inicio"], e["codigo"]))
    return prod, conteo, bajas, eventos, fotos


def simular_cronometraje(rng, prod, fotos):
    """Formato F-04: cada usuario hace las cinco tareas, una por día de medición, en orden aleatorio."""
    registros = []
    for usuario, factor in USUARIOS:
        orden = rng.sample(TAREAS, len(TAREAS))
        for repeticion, (tarea, indice_dia) in enumerate(zip(orden, DIAS_CRONOMETRAJE), start=1):
            ident, codigo, donde, mediana = tarea
            dia = INICIO + dt.timedelta(days=indice_dia)
            hora = rng.randrange(9, 18)
            momento = dt.datetime.combine(dia, dt.time(hora, rng.randrange(60)))
            verificada = fotos[(dia, hora)][codigo]
            segundos = rng.lognormvariate(math.log(mediana * factor), DISPERSION_TC)
            if rng.random() < P_PRIMERA_CORRECTA:
                primera, intentos = verificada, 1
            else:
                # La cantidad no coincide con el conteo verificado: el observador lo indica y el usuario vuelve a contar.
                error = max(1, round(max(verificada, 4) * rng.uniform(0.15, 0.4)))
                primera = verificada + error if rng.random() < 0.6 or verificada - error < 0 else verificada - error
                segundos += rng.lognormvariate(math.log(0.6 * mediana * factor), DISPERSION_TC)
                intentos = 2
            registros.append(dict(momento=momento, usuario=usuario, repeticion=repeticion, tarea=ident, codigo=codigo,
                                  donde=donde, segundos=max(8, round(segundos)), primera=primera,
                                  verificada=verificada, intentos=intentos))
    registros.sort(key=lambda r: r["momento"])
    return registros


# ------------------------------------------------------------------ indicadores


def clasificar(prod, conteo):
    """EDT 2.1.2: productos ordenados de mayor a menor volumen de salidas y corte de Pareto."""
    salidas = {c: 0 for c in prod}
    for fila in conteo:
        salidas[fila["codigo"]] += fila["salidas"]
    filas = [dict(codigo=c, nombre=p["nombre"], unidad=p["unidad"], salidas=salidas[c]) for c, p in prod.items()]
    filas.sort(key=lambda f: (-f["salidas"], f["nombre"]))
    total = sum(f["salidas"] for f in filas)
    acumulado = 0
    for i, f in enumerate(filas):
        acumulado += f["salidas"]
        f["participacion"] = 100 * f["salidas"] / total
        f["acumulado"] = 100 * acumulado / total
        f["clase"] = "A" if f["acumulado"] <= CORTE_CLASE_A else ("B" if f["acumulado"] <= CORTE_CLASE_B else "C")
        if i and f["salidas"] == filas[i - 1]["salidas"]:
            f["clase"] = filas[i - 1]["clase"]  # empate en el volumen: misma clase que el anterior
    return filas


def pv_instrumento(conteo, bajas, desde, hasta):
    """Tabla 7.1: bajas por vencimiento ÷ (inventario inicial vendible + entradas) de los perecederos × 100."""
    filas = [f for f in conteo if f["codigo"] in PERECEDEROS and desde <= f["fecha"] <= hasta]
    inicial = sum(f["vendible"] for f in filas if f["fecha"] == desde)
    entradas = sum(f["entradas"] for f in filas)
    vencidas = sum(b["cantidad"] for b in bajas if desde <= b["fecha"] <= hasta)
    disponibles = inicial + entradas
    pv = redondear(Decimal(100 * vencidas) / Decimal(disponibles)) if disponibles else None
    return dict(desde=desde, hasta=hasta, inicial=inicial, entradas=entradas, disponibles=disponibles,
                vencidas=vencidas, pv=pv)


def episodios(eventos, alta, desde, hasta, solo_con_demanda=True):
    """Tabla 7.1: un episodio cuenta si el producto es de alta rotación y hubo al menos una solicitud no atendida."""
    return [e for e in eventos if e["codigo"] in alta and desde <= e["inicio"].date() <= hasta
            and (e["no_atendidas"] > 0 or not solo_con_demanda)]


def indicadores(conteo, bajas, eventos, alta):
    fin = INICIO + dt.timedelta(days=DIAS - 1)
    semanas = []
    for s in range(SEMANAS):
        desde, hasta = rango_semana(s)
        fila = pv_instrumento(conteo, bajas, desde, hasta)
        fila["numero"] = s + 1
        fila["episodios"] = len(episodios(eventos, alta, desde, hasta))
        semanas.append(fila)
    total = pv_instrumento(conteo, bajas, INICIO, fin)
    total["episodios"] = len(episodios(eventos, alta, INICIO, fin))
    total["ag"] = redondear(Decimal(total["episodios"]) / SEMANAS)
    return semanas, total


def formula_del_sistema(conteo, bajas, eventos, alta):
    """Lo que hoy calcula ReporteService.indicadores con los mismos datos (todos los productos, por semana)."""
    semanas = []
    for s in range(SEMANAS):
        desde, hasta = rango_semana(s)
        filas = [f for f in conteo if desde <= f["fecha"] <= hasta]
        existencia = sum(f["inicial"] for f in filas if f["fecha"] == desde)
        entradas = sum(f["entradas"] for f in filas)
        disponibles = existencia + entradas
        vencidas = sum(b["cantidad"] for b in bajas if desde <= b["fecha"] <= hasta)
        semanas.append(dict(numero=s + 1, desde=desde, hasta=hasta, existencia=existencia, entradas=entradas,
                            disponibles=disponibles, vencidas=vencidas,
                            pv=redondear(Decimal(100 * vencidas) / Decimal(disponibles)),
                            ag=len(episodios(eventos, alta, desde, hasta, solo_con_demanda=False))))
    promedio_pv = redondear(sum(s["pv"] for s in semanas) / len(semanas))
    promedio_ag = redondear(Decimal(sum(s["ag"] for s in semanas)) / len(semanas))
    return semanas, promedio_pv, promedio_ag


def estadisticas_tc(registros):
    t = sorted(r["segundos"] for r in registros)
    q1, _, q3 = statistics.quantiles(t, n=4, method="inclusive")
    return dict(n=len(t), mediana=statistics.median(t), q1=q1, q3=q3, minimo=t[0], maximo=t[-1],
                media=statistics.mean(t), bajo_meta=sum(1 for x in t if x < 30),
                primera_correcta=100 * sum(1 for r in registros if r["intentos"] == 1) / len(t))


# ------------------------------------------------------------------ archivos de datos


def guardar_datos(prod, conteo, bajas, eventos, cronometraje, clases, alta, semanas, total, sistema, tc):
    nombre = lambda c: prod[c]["nombre"]  # noqa: E731
    unidad = lambda c: prod[c]["unidad"]  # noqa: E731
    si_no = lambda v: "sí" if v else "no"  # noqa: E731
    escribir_csv("F01_registro_de_inventario.csv",
                 ["fecha", "dia", "codigo", "producto", "unidad", "perecedero", "existencia_al_abrir",
                  "vendible_al_abrir", "entradas", "salidas", "bajas_por_vencimiento", "existencia_al_cerrar"],
                 [[f["fecha"].strftime("%d/%m/%Y"), DIAS_SEMANA[f["fecha"].weekday()], f["codigo"], nombre(f["codigo"]),
                   unidad(f["codigo"]), si_no(f["codigo"] in PERECEDEROS), f["inicial"], f["vendible"], f["entradas"],
                   f["salidas"], f["vencidas"], f["final"]] for f in conteo])
    escribir_csv("F02_bajas_por_vencimiento.csv",
                 ["fecha", "hora", "codigo", "producto", "unidad", "fecha_de_vencimiento_impresa", "unidades",
                  "dias_vencido_en_estante", "detectado_en", "registra"],
                 [[b["fecha"].strftime("%d/%m/%Y"), b["registro"].strftime("%H:%M"), b["codigo"], nombre(b["codigo"]),
                   unidad(b["codigo"]), b["venc"].strftime("%d/%m/%Y"), b["cantidad"], (b["fecha"] - b["venc"]).days,
                   b["revision"], b["registra"]] for b in bajas])
    escribir_csv("F03_bitacora_de_agotamientos.csv",
                 ["codigo", "producto", "alta_rotacion", "inicio", "existencia_disponible", "reposicion",
                  "duracion_horas", "solicitudes_no_atendidas", "cuenta_para_ag"],
                 [[e["codigo"], nombre(e["codigo"]), si_no(e["codigo"] in alta), e["inicio"].strftime("%d/%m/%Y %H:%M"),
                   0, e["fin"].strftime("%d/%m/%Y %H:%M") if e["fin"] else "después del 04/10/2026",
                   num((e["fin"] - e["inicio"]).total_seconds() / 3600) if e["fin"] else "", e["no_atendidas"],
                   si_no(e["codigo"] in alta and e["no_atendidas"] > 0)] for e in eventos])
    escribir_csv("F04_cronometraje_de_consultas.csv",
                 ["n", "fecha", "hora", "usuario", "repeticion", "tarea", "producto", "donde_se_consulta", "tiempo_s",
                  "primera_cantidad_informada", "cantidad_verificada", "primera_respuesta_correcta", "intentos"],
                 [[i + 1, r["momento"].strftime("%d/%m/%Y"), r["momento"].strftime("%H:%M"), r["usuario"],
                   r["repeticion"], r["tarea"], nombre(r["codigo"]), r["donde"], r["segundos"], r["primera"],
                   r["verificada"], si_no(r["intentos"] == 1), r["intentos"]] for i, r in enumerate(cronometraje)])
    escribir_csv("clasificacion_alta_rotacion.csv",
                 ["posicion", "codigo", "producto", "unidad", "salidas_14_dias", "participacion_pct", "acumulado_pct",
                  "clase", "alta_rotacion"],
                 [[i + 1, f["codigo"], f["nombre"], f["unidad"], f["salidas"], num(f["participacion"]),
                   num(f["acumulado"]), f["clase"], si_no(f["clase"] == "A")] for i, f in enumerate(clases)])
    escribir_csv("indicadores_linea_base.csv",
                 ["periodo", "desde", "hasta", "vendible_inicial_perecederos", "entradas_perecederos",
                  "unidades_disponibles", "unidades_dadas_de_baja_por_vencimiento", "pv_pct",
                  "episodios_de_agotamiento_con_demanda_no_atendida", "ag_por_semana"],
                 [[f"Semana {s['numero']}", s["desde"].strftime("%d/%m/%Y"), s["hasta"].strftime("%d/%m/%Y"),
                   s["inicial"], s["entradas"], s["disponibles"], s["vencidas"], num(s["pv"]), s["episodios"],
                   s["episodios"]] for s in semanas]
                 + [["Línea base (14 días)", total["desde"].strftime("%d/%m/%Y"), total["hasta"].strftime("%d/%m/%Y"),
                     total["inicial"], total["entradas"], total["disponibles"], total["vencidas"], num(total["pv"]),
                     total["episodios"], num(total["ag"])]])
    semanas_sis, pv_sis, ag_sis = sistema
    escribir_csv("indicadores_con_la_formula_anterior_del_sistema.csv",
                 ["semana", "desde", "hasta", "existencia_al_iniciar_todos_los_productos", "entradas", "disponibles",
                  "unidades_dadas_de_baja_por_vencimiento", "pv_pct", "eventos_de_agotamiento_alta_rotacion"],
                 [[s["numero"], s["desde"].strftime("%d/%m/%Y"), s["hasta"].strftime("%d/%m/%Y"), s["existencia"],
                   s["entradas"], s["disponibles"], s["vencidas"], num(s["pv"]), s["ag"]] for s in semanas_sis]
                 + [["Promedio", "", "", "", "", "", "", num(pv_sis), num(ag_sis)]])
    escribir_csv("tiempo_de_consulta_resumen.csv",
                 ["mediciones", "mediana_s", "q1_s", "q3_s", "minimo_s", "maximo_s", "media_s",
                  "mediciones_bajo_30_s", "pct_primera_respuesta_correcta"],
                 [[tc["n"], num(tc["mediana"]), num(tc["q1"]), num(tc["q3"]), tc["minimo"], tc["maximo"],
                   num(tc["media"]), tc["bajo_meta"], num(tc["primera_correcta"])]])


# ------------------------------------------------------------------ figuras (método dataviz: tinta, rejilla y serie)

TINTA = "#191919"
TINTA_2 = "#666666"
REJILLA = "#e7e7e7"
EJE = "#c2c2c2"
SERIE = ["#257de0", "#f47230", "#00b894"]  # validada: CVD ΔE 12,6 entre vecinos, visión normal ΔE 28,1
NEUTRO = "#b4b4b4"  # marcas que no cuentan para el indicador


def barra_h(s, x0, x1, y, alto, color, radio=4):
    r = min(radio, max(0, x1 - x0), alto / 2)
    s.ruta(f"M{x0},{y} H{x1 - r} Q{x1},{y} {x1},{y + r} V{y + alto - r} Q{x1},{y + alto} {x1 - r},{y + alto} H{x0} Z",
           color, "none", 0)


def muestra(s, x, y, color, texto):
    s.rect(x, y - 9, 12, 12, color, "none", 0, radio=3)
    s.texto(x + 18, y + 1, texto, 12.5, ancla="start", color=TINTA)
    return x + 18 + gd.ancho_texto(texto, 12.5) + 26


def punto(s, x, y, color, hueco=False):
    s.circulo(round(x, 1), round(y, 1), 5, "#ffffff" if hueco else color, color if hueco else "#ffffff", 2)


def figura_clasificacion(clases):
    filas = len(clases)
    alto_fila = 28
    top = 78
    s = gd.Svg(1000, top + filas * alto_fila + 60, "Clasificación de productos por volumen de salidas")
    x0, x1 = 250, 640
    maximo = math.ceil(max(f["participacion"] for f in clases) / 5) * 5
    escala = lambda v: x0 + (x1 - x0) * v / maximo  # noqa: E731
    x = 20
    for clase, etiqueta in (("A", "Clase A: alta rotación"), ("B", "Clase B"), ("C", "Clase C")):
        x = muestra(s, x, 24, SERIE["ABC".index(clase)], etiqueta)
    s.texto(790, top - 14, "Salidas", 12, ancla="end", color=TINTA_2)
    s.texto(885, top - 14, "Acumulado", 12, ancla="end", color=TINTA_2)
    s.texto(945, top - 14, "Clase", 12, ancla="middle", color=TINTA_2)
    abajo = top + filas * alto_fila
    for v in range(0, maximo + 1, 5):
        s.linea([(escala(v), top - 4), (escala(v), abajo)], REJILLA, 1)
        s.texto(escala(v), abajo + 18, f"{v} %", 11.5, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 40, "Participación en el volumen de salidas de los 14 días (%)", 12, color=TINTA_2)
    for i, f in enumerate(clases):
        y = top + i * alto_fila
        color = SERIE["ABC".index(f["clase"])]
        s.texto(x0 - 12, y + 18, f["nombre"], 12.5, ancla="end", color=TINTA)
        barra_h(s, x0, escala(f["participacion"]), y + 6, 16, color)
        s.texto(escala(f["participacion"]) + 6, y + 18.5, f"{num(f['participacion'])} %", 11.5, ancla="start",
                color=TINTA)
        s.texto(790, y + 18.5, f"{f['salidas']} {f['unidad'].lower()}", 12, ancla="end", color=TINTA)
        s.texto(885, y + 18.5, f"{num(f['acumulado'])} %", 12, ancla="end", color=TINTA)
        s.texto(945, y + 18.5, f["clase"], 12, ancla="middle", peso="600", color=TINTA)
        if i + 1 < filas and f["clase"] != clases[i + 1]["clase"]:
            s.linea([(20, y + alto_fila), (980, y + alto_fila)], EJE, 1)
    s.linea([(x0, top - 4), (x0, abajo)], EJE, 1)
    s.guardar("LB-01-clasificacion-alta-rotacion")


def figura_bajas(prod, bajas, semanas):
    por_producto = {}
    for b in bajas:
        por_producto.setdefault(b["codigo"], [0] * SEMANAS)[semana_de(b["fecha"])] += b["cantidad"]
    filas = sorted(por_producto.items(), key=lambda kv: (-sum(kv[1]), prod[kv[0]]["nombre"]))
    alto_fila = 46
    top = 70
    s = gd.Svg(1000, top + len(filas) * alto_fila + 64, "Unidades dadas de baja por vencimiento por producto y semana")
    x0, x1 = 250, 900
    maximo = max(max(v) for _, v in filas)
    paso = 2 if maximo <= 12 else (5 if maximo <= 30 else 10)
    maximo = math.ceil(maximo / paso) * paso
    escala = lambda v: x0 + (x1 - x0) * v / maximo  # noqa: E731
    x = 20
    for i, sem in enumerate(semanas):
        x = muestra(s, x, 24, SERIE[i], f"Semana {sem['numero']} ({sem['desde'].strftime('%d/%m')} a "
                                         f"{sem['hasta'].strftime('%d/%m')}): PV = {num(sem['pv'])} %")
    abajo = top + len(filas) * alto_fila
    for v in range(0, maximo + 1, paso):
        s.linea([(escala(v), top - 6), (escala(v), abajo)], REJILLA, 1)
        s.texto(escala(v), abajo + 18, str(v), 11.5, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 42, "Unidades dadas de baja por vencimiento (unidad de venta de cada producto)", 12,
            color=TINTA_2)
    for i, (codigo, valores) in enumerate(filas):
        y = top + i * alto_fila
        s.texto(x0 - 12, y + 24, f"{prod[codigo]['nombre']} ({prod[codigo]['unidad'].lower()})", 12.5, ancla="end",
                color=TINTA)
        for k, v in enumerate(valores):
            yb = y + 6 + k * 18
            if v:
                barra_h(s, x0, escala(v), yb, 16, SERIE[k])
            s.texto(escala(v) + 6, yb + 12.5, str(v), 11.5, ancla="start", color=TINTA)
    s.linea([(x0, top - 6), (x0, abajo)], EJE, 1)
    s.guardar("LB-02-bajas-por-vencimiento")


def figura_agotamientos(prod, eventos, alta, semanas):
    alto_fila = 46
    top = 128
    s = gd.Svg(1000, top + len(alta) * alto_fila + 80, "Agotamientos de los productos de alta rotación")
    x0, x1 = 190, 810
    t0 = dt.datetime.combine(INICIO, dt.time(0))
    escala = lambda m: x0 + (x1 - x0) * (m - t0).total_seconds() / 3600 / (DIAS * 24)  # noqa: E731
    fin_medicion = t0 + dt.timedelta(days=DIAS)
    abajo = top + len(alta) * alto_fila
    muestra(s, 20, 24, SERIE[0], "Episodio con al menos una solicitud no atendida: cuenta para AG")
    if any(e["codigo"] in alta and not e["no_atendidas"] for e in eventos):
        muestra(s, 20, 48, NEUTRO, "Existencia en cero sin solicitudes no atendidas: no cuenta")
    for sem in semanas:
        xa = escala(dt.datetime.combine(sem["desde"], dt.time(0)))
        xb = escala(dt.datetime.combine(sem["hasta"] + dt.timedelta(days=1), dt.time(0)))
        s.texto((xa + xb) / 2, top - 30, f"Semana {sem['numero']}: {sem['episodios']} episodio{'' if sem['episodios'] == 1 else 's'}", 12.5, peso="600",
                color=TINTA)
    for d in range(DIAS + 1):
        dia = INICIO + dt.timedelta(days=d)
        x = escala(dt.datetime.combine(dia, dt.time(0)))
        s.linea([(x, top - 8), (x, abajo)], EJE if d % 7 == 0 else REJILLA, 1)
        if d < DIAS:
            s.texto(x + (x1 - x0) / DIAS / 2, abajo + 18, f"{ABREV[dia.weekday()]} {dia.day}", 11, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 42, "Día de la medición (septiembre y octubre de 2026)", 12, color=TINTA_2)
    s.texto(20, abajo + 68, "Una barra que llega al borde derecho es un agotamiento que seguía abierto al terminar la "
                            "medición: la reposición llegó después del 04/10.", 11.5, ancla="start", color=TINTA_2)
    s.lineas(875, top - 22, ["Episodios", "que cuentan"], 11.5, color=TINTA_2)
    s.lineas(960, top - 22, ["Solicitudes", "no atendidas"], 11.5, color=TINTA_2)
    for i, c in enumerate(alta):
        y = top + i * alto_fila
        s.texto(x0 - 12, y + 27, prod[c]["nombre"], 12.5, ancla="end", color=TINTA)
        propios = [e for e in eventos if e["codigo"] == c]
        for e in propios:
            xa = escala(e["inicio"])
            xb = escala(e["fin"] or fin_medicion)
            color = SERIE[0] if e["no_atendidas"] else NEUTRO
            s.rect(round(xa, 1), y + 15, round(max(4, xb - xa), 1), 16, color, "none", 0, radio=3)
        s.texto(875, y + 27, str(sum(1 for e in propios if e["no_atendidas"])), 12.5, peso="600", color=TINTA)
        s.texto(960, y + 27, str(sum(e["no_atendidas"] for e in propios)), 12.5, color=TINTA)
    s.guardar("LB-03-agotamientos-alta-rotacion")


def figura_consultas(prod, registros, tc):
    alto_fila = 70
    top = 120
    s = gd.Svg(1000, top + len(TAREAS) * alto_fila + 56, "Tiempo de consulta de existencias por tarea y usuario")
    x0, x1 = 300, 960
    maximo = math.ceil(max(r["segundos"] for r in registros) / 60) * 60
    paso = 60 if maximo > 180 else 30
    escala = lambda v: x0 + (x1 - x0) * v / maximo  # noqa: E731
    abajo = top + len(TAREAS) * alto_fila
    x = 20
    for k, (usuario, _) in enumerate(USUARIOS):
        punto(s, x + 6, 20, SERIE[k])
        s.texto(x + 18, 24.5, usuario, 12.5, ancla="start", color=TINTA)
        x += 18 + gd.ancho_texto(usuario, 12.5) + 30
    punto(s, x + 6, 20, TINTA_2, hueco=True)
    s.texto(x + 18, 24.5, "La primera cantidad no coincidía y hubo que volver a contar", 12.5, ancla="start",
            color=TINTA)
    for v in range(0, maximo + 1, paso):
        s.linea([(escala(v), top - 6), (escala(v), abajo)], REJILLA, 1)
        s.texto(escala(v), abajo + 18, f"{v} s", 11.5, color=TINTA_2)
    s.texto((x0 + x1) / 2, abajo + 42, "Segundos desde que inicia la tarea hasta tener la cantidad correcta (cronómetro)",
            12, color=TINTA_2)
    s.linea([(escala(30), top - 50), (escala(30), abajo)], TINTA_2, 1.5, guiones="6 4")
    s.texto(escala(30) - 6, top - 40, "Meta: menos de 30 s", 12, ancla="end", color=TINTA)
    s.linea([(escala(tc["mediana"]), top - 26), (escala(tc["mediana"]), abajo)], TINTA, 2)
    s.texto(escala(tc["mediana"]) + 6, top - 16, f"Mediana TC = {num(tc['mediana'], 0)} s ({tc['n']} mediciones)", 12,
            ancla="start", peso="600", color=TINTA)
    for i, (ident, codigo, donde, _) in enumerate(TAREAS):
        y = top + i * alto_fila
        centro = y + alto_fila / 2
        s.texto(x0 - 14, centro - 3, f"{ident}. {prod[codigo]['nombre']}", 12.5, ancla="end", color=TINTA)
        s.texto(x0 - 14, centro + 14, donde, 11, ancla="end", color=TINTA_2)
        if i:
            s.linea([(20, y), (980, y)], REJILLA, 1)
        for r in registros:
            if r["tarea"] == ident:
                k = [u for u, _ in USUARIOS].index(r["usuario"])
                punto(s, escala(r["segundos"]), centro + (k - 1) * 16, SERIE[k], hueco=r["intentos"] > 1)
    s.linea([(x0, top - 6), (x0, abajo)], EJE, 1)
    s.guardar("LB-04-tiempo-de-consulta")


# ------------------------------------------------------------------ principal


def main():
    rng = random.Random(SEMILLA)
    prod, conteo, bajas, eventos, fotos = simular(rng)
    cronometraje = simular_cronometraje(rng, prod, fotos)
    clases = clasificar(prod, conteo)
    alta = [f["codigo"] for f in clases if f["clase"] == "A"]
    semanas, total = indicadores(conteo, bajas, eventos, set(alta))
    sistema = formula_del_sistema(conteo, bajas, eventos, set(alta))
    tc = estadisticas_tc(cronometraje)
    guardar_datos(prod, conteo, bajas, eventos, cronometraje, clases, set(alta), semanas, total, sistema, tc)

    figura_clasificacion(clases)
    figura_bajas(prod, bajas, semanas)
    figura_agotamientos(prod, eventos, alta, semanas)
    figura_consultas(prod, cronometraje, tc)
    gd.exportar_png(["LB-01-clasificacion-alta-rotacion", "LB-02-bajas-por-vencimiento",
                     "LB-03-agotamientos-alta-rotacion", "LB-04-tiempo-de-consulta"])

    print("\nClasificación por volumen de salidas (clase A = alta rotación):")
    for f in clases:
        print(f"  {f['clase']}  {f['nombre']:<24} {f['salidas']:>5} {f['unidad']:<3} {f['participacion']:5.1f} % "
              f"acumulado {f['acumulado']:5.1f} %")
    print("\nPV y AG con las fórmulas de la Tabla 7.1:")
    for s in semanas + [total]:
        print(f"  {s['desde']}..{s['hasta']}: vendible inicial {s['inicial']} + entradas {s['entradas']} = "
              f"{s['disponibles']}; vencidas {s['vencidas']}; PV {s['pv']} %; episodios {s['episodios']}")
    print(f"  AG = {total['ag']} episodios por semana")
    semanas_sis, pv_sis, ag_sis = sistema
    print("Con la fórmula anterior del sistema (antes del 04/12/2026):")
    for s in semanas_sis:
        print(f"  semana {s['numero']}: {s['existencia']} + {s['entradas']} = {s['disponibles']}; vencidas "
              f"{s['vencidas']}; PV {s['pv']} %; AG {s['ag']}")
    print(f"  promedio PV {pv_sis} %, AG {ag_sis}")
    print(f"\nTC: {tc}")
    for ident, codigo, _, _ in TAREAS:
        t = [r["segundos"] for r in cronometraje if r["tarea"] == ident]
        print(f"  {ident} {prod[codigo]['nombre']:<22} {sorted(t)} mediana {statistics.median(t)}")
    for usuario, _ in USUARIOS:
        t = [r["segundos"] for r in cronometraje if r["usuario"] == usuario]
        print(f"  {usuario:<12} {sorted(t)} mediana {statistics.median(t)}")


if __name__ == "__main__":
    main()
