"""Piloto sintético del proyecto (EDT 5.2.2 y 5.3.1).

El proyecto es un escenario hipotético: no hay mediciones de campo. Este script simula la puesta en
marcha y las dos semanas del piloto con el mismo modelo de tienda de la línea base (mismo catálogo,
demanda, proveedores y horario) y otra semilla:

  1. Del 09/11 al 22/11/2026 la tienda trabaja con el proceso anterior, igual que en la línea base.
  2. El lunes 23/11 se hace la carga inicial (EDT 5.2.1) y desde ese día se trabaja con el sistema.
  3. Del 30/11 al 13/12 (semanas 13 y 14 del cronograma) se mide el piloto.

Con el sistema cambian cuatro cosas, cada una por una función concreta (ver SUPUESTOS más abajo):
  - la venta indica el lote que sale primero (FEFO, RN-01) y el empleado casi siempre lo toma;
  - la alerta de vencimiento muestra cada día los lotes vencidos y el empleado registra la baja;
  - el propietario pide con la existencia del sistema, no con un cálculo a ojo;
  - la alerta de stock mínimo evita que olvide revisar un producto al armar el pedido.
La demanda de los clientes no cambia.

Escribe en datos/:
  reproduccion_piloto.sql         cada movimiento del piloto con su fecha y hora, para reproducirlo en el sistema
                                  (lo ejecuta MedicionPiloto; no se versiona porque se genera)
  control_reproduccion.csv        totales esperados, para comprobar que la reproducción fue fiel
  F01_registro_de_inventario.csv  control diario de la simulación (el sistema lo reemplaza con sus reportes)
  F02_bajas_por_vencimiento.csv   bajas por vencimiento, como quedan registradas en el sistema
  F03_bitacora_de_agotamientos.csv bitácora del observador, con las solicitudes que se alcanzaron a registrar
  F04_tiempos_humanos_klm.csv     parte humana del tiempo de consulta con el sistema (modelo KLM)
  consultas_a_cronometrar.csv     las 15 consultas que MedicionPiloto cronometra en el servidor

Usa una semilla fija: cada ejecución produce exactamente los mismos datos.

Uso:  python docs/documentacion-investigativa/piloto/simular_piloto.py
"""

import csv
import datetime as dt
import itertools
import math
import os
import random
import sys

sys.stdout.reconfigure(encoding="utf-8")
CARPETA = os.path.dirname(os.path.abspath(__file__))
DATOS = os.path.join(CARPETA, "datos")
LINEA_BASE = os.path.normpath(os.path.join(CARPETA, "..", "linea-base"))

# El modelo de la tienda es el de la línea base: se importa, no se copia.
sys.path.insert(0, LINEA_BASE)
import generar_linea_base as lb  # noqa: E402

SEMILLA = 20261130
PUESTA_EN_MARCHA = dt.date(2026, 11, 23)  # lunes de la semana 12: carga inicial y primer día con el sistema
INICIO = dt.date(2026, 11, 30)  # lunes de la semana 13: empieza la medición
DIAS = 14
SEMANAS = DIAS // 7
CALENTAMIENTO = 14  # días con el proceso anterior antes de la puesta en marcha
FIN_MEDICION = INICIO + dt.timedelta(days=DIAS)

# ------------------------------------------------------------------ supuestos del proceso con el sistema

# La pantalla de venta muestra el lote que sale primero. Si el empleado toma otra unidad, la reproducción registra
# el lote del que de verdad salió (en la tienda, esa diferencia se corrige con un ajuste).
P_SIGUE_FEFO = 0.9
# Cada día la alerta muestra los lotes vencidos (la tarea de las 00:05 los marca). Probabilidad de que ese día el
# empleado registre la baja; si no, sigue en la alerta al día siguiente.
P_REGISTRA_BAJA = 0.9
# Con la alerta de stock mínimo casi nunca se olvida revisar un producto al armar el pedido (antes: 0,15).
P_OLVIDA_CON_ALERTAS = 0.03
# Cuando un cliente pide un producto agotado, el empleado oprime «Un cliente lo pidió» (RF-32). A veces no alcanza.
P_REGISTRA_SOLICITUD = 0.9
# El propietario pide con la existencia del sistema (exacta, sin vencidos) y conserva su margen "por si acaso"
# (lb.COBERTURA). Se supone que en el piloto se registran todas las ventas, entradas y bajas.

# Tiempo de consulta con el sistema: modelo Keystroke-Level (Card, Moran y Newell, 1983). Segundos por operador.
KLM_M = 1.35  # preparación mental
KLM_P = 1.1  # señalar un elemento de la pantalla
KLM_B = 0.2  # oprimir y soltar
KLM_K = 0.5  # una tecla; 0,5 s es el valor para quien no escribe con fluidez
BUSQUEDA = {"T1": "leche", "T2": "arroz", "T3": "huevos", "T4": "café", "T5": "tomate"}
P_REPITE_BUSQUEDA = 0.1  # escribe mal o no ve el producto y vuelve a buscar

USUARIOS_SISTEMA = {"Propietario": "propietario", "Empleado 1": "empleado1", "Empleado 2": "empleado2"}
HORA_BAJAS = dt.time(20, 30)


def momento(dia, hora, minuto=0):
    return dt.datetime.combine(dia, dt.time(hora, minuto))


def sql_texto(valor):
    return "'" + str(valor).replace("'", "''") + "'"


def sql_momento(m):
    return f"TIMESTAMPTZ '{m:%Y-%m-%d %H:%M}:00-05'"


def escribir_csv(nombre, encabezado, filas):
    os.makedirs(DATOS, exist_ok=True)
    with open(os.path.join(DATOS, nombre), "w", encoding="utf-8-sig", newline="") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(encabezado)
        w.writerows(filas)


def leer_alta_rotacion():
    """La lista de alta rotación del piloto es la que se acordó con la línea base (clase A)."""
    with open(os.path.join(LINEA_BASE, "datos", "clasificacion_alta_rotacion.csv"), encoding="utf-8-sig") as f:
        return [fila["codigo"] for fila in csv.DictReader(f, delimiter=";") if fila["alta_rotacion"] == "sí"]


# ------------------------------------------------------------------ simulación


def simular(rng, alta):
    inicio_sim = PUESTA_EN_MARCHA - dt.timedelta(days=CALENTAMIENTO)
    medir = lambda d: INICIO <= d < FIN_MEDICION  # noqa: E731
    con_sistema = lambda d: d >= PUESTA_EN_MARCHA  # noqa: E731
    numeros = itertools.count(1)

    def nuevo_lote(venc, cant, ingreso):
        return dict(id=f"PL-{next(numeros):04d}", venc=venc, cant=cant, ingreso=ingreso, frente=False)

    prod = {}
    for codigo, nombre, unidad, vida, demanda, precio, proveedor, empaque in lb.PRODUCTOS:
        lote = nuevo_lote(None if vida is None else inicio_sim + dt.timedelta(days=round(vida * 0.6)),
                          max(empaque, round(demanda * 4)), dt.datetime.combine(inicio_sim, dt.time(6)))
        prod[codigo] = dict(codigo=codigo, nombre=nombre, unidad=unidad, vida=vida, demanda=demanda, precio=precio,
                            proveedor=proveedor, empaque=empaque, lotes=[lote], pedido=0)

    vendibles = lambda p, d: [l for l in p["lotes"] if l["cant"] > 0 and (l["venc"] is None or l["venc"] >= d)]  # noqa: E731
    fisica = lambda p: sum(l["cant"] for l in p["lotes"])  # noqa: E731
    vendible = lambda p, d: sum(l["cant"] for l in vendibles(p, d))  # noqa: E731

    registro = []  # lo que queda en el sistema, en orden: (momento, orden, secuencia, tipo, datos)
    secuencia = itertools.count()
    conteo, bajas, eventos, fotos = [], [], [], {}
    abiertos = {}

    def anotar(m, orden, tipo, **datos):
        registro.append((m, orden, next(secuencia), tipo, datos))

    def abrir(codigo, m, en_sistema):
        # en_sistema: el disparador del sistema abre el mismo evento en el mismo momento (una venta o la tarea diaria
        # dejan el producto sin existencia vigente). Si no, el sistema no lo tiene hasta la primera solicitud.
        if codigo not in abiertos:
            abiertos[codigo] = dict(codigo=codigo, inicio=m, fin=None, no_atendidas=0, registradas=0,
                                    en_sistema=en_sistema, inicio_sistema=m if en_sistema else None)

    def cerrar(codigo, m):
        evento = abiertos.pop(codigo, None)
        if evento:
            evento["fin"] = m
            eventos.append(evento)

    dia = inicio_sim
    while dia < FIN_MEDICION:
        dow = dia.weekday()
        sistema = con_sistema(dia)
        apertura = momento(dia, 7)

        if dia == PUESTA_EN_MARCHA:
            # Carga inicial antes de abrir: se cuenta lo que hay; lo vencido se bota y lo demás se carga por lote.
            for c, p in prod.items():
                p["lotes"] = [l for l in p["lotes"] if l["cant"] > 0 and (l["venc"] is None or l["venc"] >= dia)]
                for l in p["lotes"]:
                    anotar(momento(dia, 6, 30), 0, "carga", codigo=c, lote=l, cantidad=l["cant"])
            # Los agotamientos que venían del proceso anterior no existen en el sistema: si un cliente pide uno de
            # esos productos, la primera solicitud abre el evento (AgotamientoService).
            for evento in abiertos.values():
                evento["en_sistema"] = False

        inicial = {c: fisica(p) for c, p in prod.items()}
        inicial_vendible = {c: vendible(p, dia) for c, p in prod.items()}
        entradas = {c: 0 for c in prod}
        salidas = {c: 0 for c in prod}
        vencidas = {c: 0 for c in prod}

        if sistema:
            # 00:05: la tarea diaria marca como vencidos los lotes con fecha pasada (RF-22). Si el producto queda sin
            # existencia vigente, el disparador abre el agotamiento a esa hora.
            anotar(momento(dia, 0, 5), 0, "marcar", dia=dia)
            for c, p in prod.items():
                if not vendibles(p, dia) and any(l["cant"] > 0 and l["venc"] is not None and l["venc"] < dia
                                                 and l["venc"] >= dia - dt.timedelta(days=1) for l in p["lotes"]):
                    abrir(c, momento(dia, 0, 5), True)

        # Llega la mercancía pedida ayer.
        for c, p in prod.items():
            if p["pedido"] and dow in lb.PROVEEDORES[p["proveedor"]][1]:
                venc = None
                if p["vida"]:
                    venc = dia + dt.timedelta(days=max(1, round(p["vida"] * rng.uniform(*lb.FRESCURA_AL_LLEGAR))))
                lote = nuevo_lote(venc, p["pedido"], apertura)
                p["lotes"].append(lote)
                entradas[c] = p["pedido"]
                p["pedido"] = 0
                if sistema:
                    anotar(apertura, 0, "entrada", codigo=c, lote=lote, cantidad=lote["cant"])
                cerrar(c, apertura)
        if not sistema:
            for c, p in prod.items():
                if not vendibles(p, dia):
                    abrir(c, apertura, False)

        # Ventas por hora. Cada cliente que pide un producto agotado es una solicitud no atendida.
        ruido = {c: rng.lognormvariate(-lb.VARIACION_DIARIA ** 2 / 2, lb.VARIACION_DIARIA) for c in prod}
        for i, hora in enumerate(lb.HORAS):
            for c, p in prod.items():
                lam = p["demanda"] * ruido[c] * lb.FACTOR_DIA[dow] * lb.PESO_HORA[i] / sum(lb.PESO_HORA)
                for minuto in sorted(rng.randrange(60) for _ in range(lb.poisson(rng, lam))):
                    m = momento(dia, hora, minuto)
                    disponibles = vendibles(p, dia)
                    if not disponibles:
                        abrir(c, m, False)
                        evento = abiertos[c]
                        evento["no_atendidas"] += 1
                        if sistema and rng.random() < P_REGISTRA_SOLICITUD:
                            anotar(m, 1, "solicitud", codigo=c, abre=not evento["en_sistema"])
                            if not evento["en_sistema"]:
                                evento["en_sistema"], evento["inicio_sistema"] = True, m
                            evento["registradas"] += 1
                        continue
                    if sistema:
                        fefo = min(disponibles, key=lambda l: (l["venc"] or dt.date.max, l["ingreso"]))
                        lote = fefo if rng.random() < P_SIGUE_FEFO else max(disponibles, key=lambda l: l["ingreso"])
                    else:
                        frente = [l for l in disponibles if l["frente"]]
                        if frente and rng.random() < 0.8:
                            lote = min(frente, key=lambda l: l["venc"])
                        elif rng.random() < lb.P_SACA_EL_MAS_NUEVO:
                            lote = max(disponibles, key=lambda l: l["ingreso"])
                        else:
                            lote = min(disponibles, key=lambda l: (l["venc"] or dt.date.max, l["ingreso"]))
                    lote["cant"] -= 1
                    salidas[c] += 1
                    if sistema:
                        anotar(m, 1, "venta", codigo=c, lote=lote, usuario="empleado1" if hora < 14 else "empleado2")
                    if not vendibles(p, dia):
                        abrir(c, m, sistema)
            if medir(dia):
                fotos[(dia, hora)] = {c: vendible(p, dia) for c, p in prod.items()}

        # Vencidos que se retiran al cierre.
        if sistema:
            # La alerta de vencimiento muestra todos los lotes vencidos con existencia; el empleado registra la baja.
            for c, p in prod.items():
                for lote in p["lotes"]:
                    if lote["cant"] > 0 and lote["venc"] is not None and lote["venc"] < dia \
                            and rng.random() < P_REGISTRA_BAJA:
                        registro_baja = dt.datetime.combine(dia, HORA_BAJAS)
                        anotar(registro_baja, 2, "baja", codigo=c, lote=lote, cantidad=lote["cant"])
                        if medir(dia):
                            bajas.append(dict(fecha=dia, codigo=c, venc=lote["venc"], cantidad=lote["cant"],
                                              registro=registro_baja, revision="Alerta de vencimiento",
                                              registra="Empleado 2"))
                        vencidas[c] += lote["cant"]
                        lote["cant"] = 0
        else:
            semanal = dow == 5
            for c, p in prod.items():
                if p["vida"] is None or not (semanal or p["vida"] <= lb.VIDA_CORTA):
                    continue
                for lote in p["lotes"]:
                    if lote["cant"] <= 0:
                        continue
                    if lote["venc"] < dia and rng.random() < (lb.P_DETECTA_VENCIDO if semanal else lb.P_DETECTA_DIARIO):
                        vencidas[c] += lote["cant"]
                        lote["cant"] = 0
                    elif semanal and lote["venc"] >= dia and (lote["venc"] - dia).days <= 3:
                        lote["frente"] = True
        for p in prod.values():
            p["lotes"] = [l for l in p["lotes"] if l["cant"] > 0]

        # Al cierre, el propietario pide lo que falta hasta la próxima entrega.
        manana = dia + dt.timedelta(days=1)
        for c, p in prod.items():
            dias_entrega = lb.PROVEEDORES[p["proveedor"]][1]
            if manana.weekday() not in dias_entrega:
                continue
            if rng.random() < (P_OLVIDA_CON_ALERTAS if sistema else lb.P_OLVIDA):
                continue
            percibido = vendible(p, dia) if sistema else fisica(p) * rng.uniform(*lb.ERROR_PERCEPCION)
            cobertura = lb.dias_hasta_siguiente_entrega(manana, dias_entrega)
            objetivo = p["demanda"] * (sum(lb.FACTOR_DIA) / 7) * cobertura * lb.COBERTURA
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
    eventos.sort(key=lambda e: (e["inicio"], e["codigo"]))
    registro.sort(key=lambda r: (r[0], r[1], r[2]))
    return prod, conteo, bajas, eventos, fotos, registro


def simular_cronometraje(rng, prod, fotos):
    """Parte humana del F-04 con el sistema: mismas tareas, usuarios y días que la línea base, modelo KLM."""
    registros = []
    for usuario, factor in lb.USUARIOS:
        orden = rng.sample(lb.TAREAS, len(lb.TAREAS))
        for repeticion, (tarea, indice_dia) in enumerate(zip(orden, lb.DIAS_CRONOMETRAJE), start=1):
            ident, codigo, _, _ = tarea
            dia = INICIO + dt.timedelta(days=indice_dia)
            hora = rng.randrange(9, 18)
            m = dt.datetime.combine(dia, dt.time(hora, rng.randrange(60)))
            texto = BUSQUEDA[ident]
            # Tocar «Existencias» en el menú, tocar el buscador, escribir y Enter, ubicar la fila y leer la cantidad.
            klm = (KLM_M + KLM_P + KLM_B) * 2 + KLM_K * (len(texto) + 1) + KLM_M
            busquedas = 1
            if rng.random() < P_REPITE_BUSQUEDA:
                klm += KLM_M + KLM_P + KLM_B + KLM_K * (len(texto) + 1)
                busquedas = 2
            humano = rng.lognormvariate(math.log(klm * factor), lb.DISPERSION_TC)
            registros.append(dict(momento=m, usuario=usuario, repeticion=repeticion, tarea=ident, codigo=codigo,
                                  texto=texto, klm=klm, humano=humano, busquedas=busquedas,
                                  verificada=fotos[(dia, hora)][codigo]))
    registros.sort(key=lambda r: r["momento"])
    return registros


# ------------------------------------------------------------------ reproducción en el sistema


def escribir_reproduccion(prod, registro, alta):
    """Script SQL que deja en una base vacía del sistema lo mismo que habrían registrado los usuarios."""
    sello = ("UPDATE evento_agotamiento SET inicio = CASE WHEN inicio = now() THEN {m} ELSE inicio END, "
             "fin = CASE WHEN fin = now() THEN {m} ELSE fin END WHERE inicio = now() OR fin = now();")
    producto = lambda c: f"(SELECT id FROM producto WHERE codigo = '{c}')"  # noqa: E731
    lote_id = lambda l: f"(SELECT id FROM lote WHERE codigo_lote = '{l['id']}')"  # noqa: E731
    usuario = lambda u: f"(SELECT id FROM usuario WHERE username = '{u}')"  # noqa: E731
    minimos = {"7709990000011": 12, "7709990000028": 4, "7709990000035": 3, "7709990000042": 5,
               "7709990000059": 6, "7709990000066": 5, "7709990000073": 10, "7709990000080": 5,
               "7709990000097": 5, "7709990000103": 4, "7709990000110": 6, "7709990000127": 3,
               "7709990000134": 12, "7709990000141": 12, "7709990000158": 4, "7709990000165": 4,
               "7709990000172": 3, "7709990000189": 5, "7709990000196": 5}
    categorias = {"LAC": "Lácteos y huevos", "AVI": "Lácteos y huevos", "PAN": "Panadería", "BEB": "Bebidas",
                  "PLA": "Frutas y verduras"}
    categoria_dis = {"7709990000158": "Aseo y hogar", "7709990000165": "Aseo y hogar", "7709990000172": "Carnes frías"}
    lineas = [
        "-- Reproducción del piloto sintético (generada por simular_piloto.py; no editar a mano).",
        "-- La ejecuta MedicionPiloto en una base vacía, en una sola transacción, con los disparadores del sistema.",
        "-- Los disparadores fechan los agotamientos con now(); después de cada movimiento se cambia esa marca por la",
        "-- fecha y hora simulada. Mientras tanto se suspende la restricción fin >= inicio, que se vuelve a crear al",
        "-- final y comprueba todas las filas.",
        "ALTER TABLE evento_agotamiento DROP CONSTRAINT ck_evento_agotamiento_fechas;",
        "UPDATE usuario SET nombre_completo = 'Propietario (piloto)', debe_cambiar_clave = FALSE "
        "WHERE username = 'propietario';",
        "INSERT INTO usuario (nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave) VALUES "
        "('Empleado 1 (piloto)', 'empleado1', '!sin-acceso', 'OPERADOR', TRUE, FALSE), "
        "('Empleado 2 (piloto)', 'empleado2', '!sin-acceso', 'OPERADOR', TRUE, FALSE);",
        "INSERT INTO categoria (nombre) VALUES ('Lácteos y huevos'), ('Panadería'), ('Granos y abarrotes'), "
        "('Bebidas'), ('Aseo y hogar'), ('Carnes frías'), ('Frutas y verduras');",
    ]
    proveedores = [(k, v[0]) for k, v in lb.PROVEEDORES.items() if k != "PLA"]
    lineas.append("INSERT INTO proveedor (nombre) VALUES " + ", ".join(f"({sql_texto(n)})" for _, n in proveedores) + ";")
    filas = []
    for c, p in prod.items():
        categoria = categorias.get(p["proveedor"]) or categoria_dis.get(c, "Granos y abarrotes")
        proveedor = "NULL" if p["proveedor"] == "PLA" else \
            f"(SELECT id FROM proveedor WHERE nombre = {sql_texto(lb.PROVEEDORES[p['proveedor']][0])})"
        filas.append(f"({sql_texto(c)}, {sql_texto(p['nombre'])}, "
                     f"(SELECT id FROM categoria WHERE nombre = {sql_texto(categoria)}), {proveedor}, "
                     f"'{p['unidad']}', {minimos[c]}, {'TRUE' if c in lb.PERECEDEROS else 'FALSE'}, "
                     f"{'TRUE' if c in alta else 'FALSE'}, {p['precio']}, TRUE)")
    lineas.append("INSERT INTO producto (codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, "
                  "perecedero, alta_rotacion, precio_venta, activo) VALUES " + ", ".join(filas) + ";")

    totales = {}
    solicitudes = 0
    for m, _, _, tipo, d in registro:
        if tipo == "marcar":
            lineas.append(f"SELECT marcar_lotes_vencidos(DATE '{d['dia']:%Y-%m-%d}');")
        elif tipo in ("carga", "entrada"):
            l, p = d["lote"], prod[d["codigo"]]
            venc = "NULL" if l["venc"] is None else f"DATE '{l['venc']:%Y-%m-%d}'"
            costo = round(p["precio"] * 0.72 / 50) * 50
            lineas.append(f"INSERT INTO lote (producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, "
                          f"cantidad_inicial, costo_unitario) VALUES ({producto(d['codigo'])}, "
                          f"(SELECT proveedor_id FROM producto WHERE codigo = '{d['codigo']}'), '{l['id']}', {venc}, "
                          f"{sql_momento(m)}, {d['cantidad']}, {costo});")
            observacion = "'Carga inicial del piloto'" if tipo == "carga" else "NULL"
            lineas.append(f"INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, observacion, usuario_id, "
                          f"fecha_hora) VALUES ({lote_id(l)}, 'ENTRADA', {d['cantidad']}, gen_random_uuid(), {observacion}, "
                          f"{usuario('propietario')}, {sql_momento(m)});")
            totales["ENTRADA"] = totales.get("ENTRADA", 0) + d["cantidad"]
        elif tipo == "venta":
            lineas.append(f"INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id, fecha_hora) VALUES "
                          f"({lote_id(d['lote'])}, 'SALIDA_VENTA', 1, gen_random_uuid(), {usuario(d['usuario'])}, "
                          f"{sql_momento(m)});")
            totales["SALIDA_VENTA"] = totales.get("SALIDA_VENTA", 0) + 1
        elif tipo == "baja":
            lineas.append(f"INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id, fecha_hora) VALUES "
                          f"({lote_id(d['lote'])}, 'BAJA_VENCIMIENTO', {d['cantidad']}, gen_random_uuid(), "
                          f"{usuario('empleado2')}, {sql_momento(m)});")
            totales["BAJA_VENCIMIENTO"] = totales.get("BAJA_VENCIMIENTO", 0) + d["cantidad"]
        elif tipo == "solicitud":
            solicitudes += 1
            if d["abre"]:
                # Igual que AgotamientoService: sin evento abierto ni existencia, la primera solicitud lo abre.
                lineas.append(f"INSERT INTO evento_agotamiento (producto_id, inicio, solicitudes_no_atendidas) VALUES "
                              f"({producto(d['codigo'])}, {sql_momento(m)}, 1);")
            else:
                lineas.append(f"UPDATE evento_agotamiento SET solicitudes_no_atendidas = solicitudes_no_atendidas + 1 "
                              f"WHERE producto_id = {producto(d['codigo'])} AND fin IS NULL;")
            continue
        lineas.append(sello.format(m=sql_momento(m)))
    lineas.append("ALTER TABLE evento_agotamiento ADD CONSTRAINT ck_evento_agotamiento_fechas "
                  "CHECK (fin IS NULL OR fin >= inicio);")
    os.makedirs(DATOS, exist_ok=True)
    with open(os.path.join(DATOS, "reproduccion_piloto.sql"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lineas) + "\n")
    return totales, solicitudes


def guardar_datos(prod, conteo, bajas, eventos, cronometraje, alta, totales, solicitudes):
    nombre = lambda c: prod[c]["nombre"]  # noqa: E731
    unidad = lambda c: prod[c]["unidad"]  # noqa: E731
    si_no = lambda v: "sí" if v else "no"  # noqa: E731
    en_sistema = [e for e in eventos if e["en_sistema"]]
    escribir_csv("control_reproduccion.csv", ["control", "valor"],
                 [["movimientos_ENTRADA", totales.get("ENTRADA", 0)],
                  ["movimientos_SALIDA_VENTA", totales.get("SALIDA_VENTA", 0)],
                  ["movimientos_BAJA_VENCIMIENTO", totales.get("BAJA_VENCIMIENTO", 0)],
                  ["eventos_de_agotamiento", len(en_sistema)],
                  ["eventos_abiertos_al_final", sum(1 for e in en_sistema if e["fin"] is None)],
                  ["solicitudes_registradas", solicitudes],
                  ["episodios_ag_esperados_en_el_sistema",
                   sum(1 for e in en_sistema if e["codigo"] in alta and e["registradas"] > 0
                       and INICIO <= e["inicio_sistema"].date() < FIN_MEDICION)]]
                 + [[f"existencia_final_{c}", sum(l["cant"] for l in p["lotes"])] for c, p in prod.items()])
    escribir_csv("F01_registro_de_inventario.csv",
                 ["fecha", "dia", "codigo", "producto", "unidad", "perecedero", "existencia_al_abrir",
                  "vendible_al_abrir", "entradas", "salidas", "bajas_por_vencimiento", "existencia_al_cerrar"],
                 [[f["fecha"].strftime("%d/%m/%Y"), lb.DIAS_SEMANA[f["fecha"].weekday()], f["codigo"],
                   nombre(f["codigo"]), unidad(f["codigo"]), si_no(f["codigo"] in lb.PERECEDEROS), f["inicial"],
                   f["vendible"], f["entradas"], f["salidas"], f["vencidas"], f["final"]] for f in conteo])
    escribir_csv("F02_bajas_por_vencimiento.csv",
                 ["fecha", "hora", "codigo", "producto", "unidad", "fecha_de_vencimiento", "unidades",
                  "dias_vencido_en_estante", "detectado_en", "registra"],
                 [[b["fecha"].strftime("%d/%m/%Y"), b["registro"].strftime("%H:%M"), b["codigo"], nombre(b["codigo"]),
                   unidad(b["codigo"]), b["venc"].strftime("%d/%m/%Y"), b["cantidad"], (b["fecha"] - b["venc"]).days,
                   b["revision"], b["registra"]] for b in bajas])
    medidos = [e for e in eventos if INICIO <= e["inicio"].date() < FIN_MEDICION]
    escribir_csv("F03_bitacora_de_agotamientos.csv",
                 ["codigo", "producto", "alta_rotacion", "inicio", "existencia_disponible", "reposicion",
                  "duracion_horas", "solicitudes_no_atendidas", "solicitudes_registradas_en_el_sistema",
                  "inicio_en_el_sistema", "cuenta_para_ag"],
                 [[e["codigo"], nombre(e["codigo"]), si_no(e["codigo"] in alta), e["inicio"].strftime("%d/%m/%Y %H:%M"),
                   0, e["fin"].strftime("%d/%m/%Y %H:%M") if e["fin"] else "después del 13/12/2026",
                   lb.num((e["fin"] - e["inicio"]).total_seconds() / 3600) if e["fin"] else "", e["no_atendidas"],
                   e["registradas"],
                   e["inicio_sistema"].strftime("%d/%m/%Y %H:%M") if e["inicio_sistema"] else "no quedó en el sistema",
                   si_no(e["codigo"] in alta and e["no_atendidas"] > 0)] for e in medidos])
    escribir_csv("F04_tiempos_humanos_klm.csv",
                 ["n", "fecha", "hora", "usuario", "repeticion", "tarea", "producto", "texto_buscado", "busquedas",
                  "tiempo_klm_s", "tiempo_humano_s", "cantidad_verificada"],
                 [[i + 1, r["momento"].strftime("%d/%m/%Y"), r["momento"].strftime("%H:%M"), r["usuario"],
                   r["repeticion"], r["tarea"], nombre(r["codigo"]), r["texto"], r["busquedas"], lb.num(r["klm"], 2),
                   lb.num(r["humano"], 2), r["verificada"]] for i, r in enumerate(cronometraje)])
    escribir_csv("consultas_a_cronometrar.csv", ["n", "tarea", "texto_buscado", "busquedas"],
                 [[i + 1, r["tarea"], r["texto"], r["busquedas"]] for i, r in enumerate(cronometraje)])


def main():
    rng = random.Random(SEMILLA)
    alta = leer_alta_rotacion()
    prod, conteo, bajas, eventos, fotos, registro = simular(rng, set(alta))
    cronometraje = simular_cronometraje(rng, prod, fotos)
    totales, solicitudes = escribir_reproduccion(prod, registro, set(alta))
    guardar_datos(prod, conteo, bajas, eventos, cronometraje, set(alta), totales, solicitudes)

    fin = FIN_MEDICION - dt.timedelta(days=1)
    print("PV y AG del piloto con las fórmulas de la Tabla 7.1 (control de la simulación):")
    for s in range(SEMANAS):
        desde = INICIO + dt.timedelta(days=7 * s)
        hasta = desde + dt.timedelta(days=6)
        pv = lb.pv_instrumento(conteo, bajas, desde, hasta)
        ep = lb.episodios(eventos, set(alta), desde, hasta)
        print(f"  semana {s + 1}: {pv['inicial']} + {pv['entradas']} = {pv['disponibles']}; vencidas "
              f"{pv['vencidas']}; PV {pv['pv']} %; episodios {len(ep)}")
    pv = lb.pv_instrumento(conteo, bajas, INICIO, fin)
    ep = lb.episodios(eventos, set(alta), INICIO, fin)
    print(f"  total: {pv['inicial']} + {pv['entradas']} = {pv['disponibles']}; vencidas {pv['vencidas']}; "
          f"PV {pv['pv']} %; episodios {len(ep)} -> AG {lb.redondear(len(ep) / SEMANAS)}")
    registrados = [e for e in ep if e["registradas"] > 0]
    print(f"  episodios con alguna solicitud registrada en el sistema: {len(registrados)}")
    print(f"  movimientos a reproducir: {totales}; solicitudes registradas: {solicitudes}; "
          f"líneas SQL: {sum(1 for _ in open(os.path.join(DATOS, 'reproduccion_piloto.sql'), encoding='utf-8'))}")
    t = sorted(r["humano"] for r in cronometraje)
    print(f"  TC (parte humana, KLM): mediana {t[len(t) // 2]:.1f} s, mínimo {t[0]:.1f}, máximo {t[-1]:.1f}")


if __name__ == "__main__":
    main()
