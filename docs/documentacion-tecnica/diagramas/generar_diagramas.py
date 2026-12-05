"""Genera los diagramas de la documentación técnica.

Uso (desde la raíz del repositorio):
    python docs/documentacion-tecnica/diagramas/generar_diagramas.py

Escribe cada diagrama en svg/, el proceso actual en BPMN 2.0 (proceso-actual.bpmn,
para importarlo en Bizagi Modeler) y, si encuentra Chrome o Edge, las imágenes PNG
en png/ para pegarlas en el documento del trabajo de grado. Solo usa la biblioteca
estándar de Python.
"""

import math
import os
import shutil
import subprocess
import sys
from xml.sax.saxutils import escape

CARPETA = os.path.dirname(os.path.abspath(__file__))
FUENTE = "Segoe UI, Arial, Helvetica, sans-serif"

AZUL = "#1F4E79"
AZUL_CLARO = "#E8F1FB"
GRIS = "#555555"
GRIS_CLARO = "#F4F4F4"
VERDE = "#2E7D32"
ROJO = "#B71C1C"
AMARILLO = "#FFF4CC"
OCRE = "#9A7500"
NARANJA_CLARO = "#FDEBD3"
NARANJA = "#B35C00"


# ---------------------------------------------------------------- texto


def ancho_texto(texto, tam):
    total = 0.0
    for c in texto:
        if c in "il.,:;|!'ítjfrI ()[]":
            total += 0.31
        elif c in "mwMWOQGD@%":
            total += 0.82
        elif c.isupper() or c in "0123456789#_":
            total += 0.62
        else:
            total += 0.53
    return total * tam


def partir(texto, ancho, tam):
    lineas = []
    for parrafo in texto.split("\n"):
        actual = ""
        for palabra in parrafo.split(" "):
            prueba = palabra if not actual else actual + " " + palabra
            if ancho_texto(prueba, tam) <= ancho or not actual:
                actual = prueba
            else:
                lineas.append(actual)
                actual = palabra
        lineas.append(actual)
    return lineas


# ---------------------------------------------------------------- SVG


class Svg:
    def __init__(self, ancho, alto, titulo):
        self.ancho = ancho
        self.alto = alto
        self.titulo = titulo
        self.partes = []

    def agregar(self, crudo):
        self.partes.append(crudo)

    @staticmethod
    def _trazo(color, grosor, guiones):
        t = f' stroke="{color}" stroke-width="{grosor}"'
        if guiones:
            t += f' stroke-dasharray="{guiones}"'
        return t

    def rect(self, x, y, w, h, relleno="#ffffff", color="#333333", grosor=1.3, radio=0, guiones=None, extra=""):
        self.agregar(
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{radio}" ry="{radio}" fill="{relleno}"'
            f'{self._trazo(color, grosor, guiones)} {extra}/>'
        )

    def circulo(self, cx, cy, r, relleno="#ffffff", color="#333333", grosor=1.3, guiones=None):
        self.agregar(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{relleno}"{self._trazo(color, grosor, guiones)}/>')

    def elipse(self, cx, cy, rx, ry, relleno="#ffffff", color="#333333", grosor=1.3):
        self.agregar(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{relleno}"{self._trazo(color, grosor, None)}/>')

    def poligono(self, puntos, relleno="#ffffff", color="#333333", grosor=1.3):
        p = " ".join(f"{x},{y}" for x, y in puntos)
        self.agregar(f'<polygon points="{p}" fill="{relleno}"{self._trazo(color, grosor, None)}/>')

    def ruta(self, d, relleno="none", color="#333333", grosor=1.3, guiones=None):
        self.agregar(f'<path d="{d}" fill="{relleno}"{self._trazo(color, grosor, guiones)}/>')

    def linea(self, puntos, color="#333333", grosor=1.3, guiones=None, inicio=None, fin=None):
        p = " ".join(f"{x},{y}" for x, y in puntos)
        m = ""
        if inicio:
            m += f' marker-start="url(#{inicio})"'
        if fin:
            m += f' marker-end="url(#{fin})"'
        self.agregar(f'<polyline points="{p}" fill="none"{self._trazo(color, grosor, guiones)}{m}/>')

    def texto(self, x, y, s, tam=12, ancla="middle", peso="normal", color="#222222", cursiva=False, girar=None):
        estilo = ' font-style="italic"' if cursiva else ""
        rot = f' transform="rotate({girar} {x} {y})"' if girar is not None else ""
        self.agregar(
            f'<text x="{x}" y="{y}" font-family="{FUENTE}" font-size="{tam}" font-weight="{peso}" fill="{color}"'
            f' text-anchor="{ancla}"{estilo}{rot}>{escape(s)}</text>'
        )

    def lineas(self, x, cy, lineas, tam=12, ancla="middle", peso="normal", color="#222222", cursiva=False, interlineado=1.22):
        alto = tam * interlineado
        y0 = cy - (len(lineas) - 1) * alto / 2 + tam * 0.35
        for i, s in enumerate(lineas):
            self.texto(x, round(y0 + i * alto, 1), s, tam, ancla, peso, color, cursiva)

    def texto_en_caja(self, x, y, w, h, s, tam=12, peso="normal", color="#222222", margen=8, cursiva=False):
        self.lineas(x + w / 2, y + h / 2, partir(s, w - 2 * margen, tam), tam, "middle", peso, color, cursiva)

    def etiqueta(self, x, y, s, tam=11, ancla="middle", color="#333333", fondo=True, cursiva=False, peso="normal"):
        """Texto de una línea con fondo blanco para que no lo tape una flecha."""
        if fondo:
            w = ancho_texto(s, tam) + 6
            x0 = x - w / 2 if ancla == "middle" else (x - 3 if ancla == "start" else x - w + 3)
            self.rect(round(x0, 1), round(y - tam * 0.95, 1), round(w, 1), round(tam * 1.3, 1), "#ffffff", "none", 0)
        self.texto(x, y, s, tam, ancla, peso, color, cursiva)

    def guardar(self, nombre):
        defs = f"""<defs>
<marker id="flecha" viewBox="0 0 10 10" refX="9.5" refY="5" markerWidth="9" markerHeight="9" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#333333"/></marker>
<marker id="flecha_azul" viewBox="0 0 10 10" refX="9.5" refY="5" markerWidth="9" markerHeight="9" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{AZUL}"/></marker>
<marker id="abierta" viewBox="0 0 10 10" refX="9.5" refY="5" markerWidth="11" markerHeight="11" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10" fill="none" stroke="#333333" stroke-width="1.3"/></marker>
<marker id="triangulo" viewBox="0 0 12 12" refX="11.5" refY="6" markerWidth="16" markerHeight="16" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L12,6 L0,12 z" fill="#ffffff" stroke="#333333" stroke-width="1.2"/></marker>
<marker id="mensaje_fin" viewBox="0 0 12 12" refX="11.5" refY="6" markerWidth="12" markerHeight="12" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L12,6 L0,12 z" fill="#ffffff" stroke="#333333" stroke-width="1.1"/></marker>
<marker id="mensaje_inicio" viewBox="0 0 10 10" refX="5" refY="5" markerWidth="9" markerHeight="9" markerUnits="userSpaceOnUse"><circle cx="5" cy="5" r="4" fill="#ffffff" stroke="#333333" stroke-width="1.1"/></marker>
</defs>"""
        contenido = "\n".join(self.partes)
        svg = (
            f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.ancho}" height="{self.alto}" '
            f'viewBox="0 0 {self.ancho} {self.alto}">\n<title>{escape(self.titulo)}</title>\n{defs}\n'
            f'<rect width="{self.ancho}" height="{self.alto}" fill="#ffffff"/>\n{contenido}\n</svg>\n'
        )
        ruta = os.path.join(CARPETA, "svg", nombre + ".svg")
        os.makedirs(os.path.dirname(ruta), exist_ok=True)
        with open(ruta, "w", encoding="utf-8", newline="\n") as f:
            f.write(svg)
        return ruta


# ---------------------------------------------------------------- figuras comunes


def actor(s, cx, cy, nombre, tam=12, ancho=130):
    """Muñeco UML con el centro del cuerpo en (cx, cy)."""
    s.circulo(cx, cy - 38, 11, "#ffffff", "#333333", 1.4)
    s.linea([(cx, cy - 27), (cx, cy + 5)], grosor=1.4)
    s.linea([(cx - 18, cy - 15), (cx + 18, cy - 15)], grosor=1.4)
    s.linea([(cx - 14, cy + 28), (cx, cy + 5), (cx + 14, cy + 28)], grosor=1.4)
    s.lineas(cx, cy + 48 + (len(partir(nombre, ancho, tam)) - 1) * tam * 0.6, partir(nombre, ancho, tam), tam, peso="600")


def borde_elipse(cx, cy, rx, ry, px, py):
    dx, dy = px - cx, py - cy
    if dx == 0 and dy == 0:
        return cx, cy
    t = 1 / math.sqrt((dx * dx) / (rx * rx) + (dy * dy) / (ry * ry))
    return round(cx + dx * t, 1), round(cy + dy * t, 1)


def caja_3d(s, x, y, w, h, estereotipo, nombre, relleno="#ffffff", profundidad=12):
    """Nodo UML de despliegue."""
    d = profundidad
    s.poligono([(x, y), (x + d, y - d), (x + w + d, y - d), (x + w, y)], "#e9e9e9")
    s.poligono([(x + w, y), (x + w + d, y - d), (x + w + d, y + h - d), (x + w, y + h)], "#d6d6d6")
    s.rect(x, y, w, h, relleno, "#333333", 1.3)
    s.texto(x + w / 2, y + 18, f"«{estereotipo}»", 11, color=GRIS)
    s.texto(x + w / 2, y + 34, nombre, 13, peso="bold")


def cilindro(s, x, y, w, h, relleno="#ffffff"):
    ry = 10
    s.ruta(
        f"M{x},{y + ry} L{x},{y + h - ry} A{w / 2},{ry} 0 0 0 {x + w},{y + h - ry} L{x + w},{y + ry}",
        relleno,
        "#333333",
        1.3,
    )
    s.elipse(x + w / 2, y + ry, w / 2, ry, relleno)


# ================================================================ 1. BPMN del proceso actual

POOLS = {
    "pool_proveedor": dict(nombre="Proveedor", x=20, y=20, w=1500, h=60),
    "pool_tienda": dict(nombre="Tienda de abarrotes", x=20, y=110, w=1500, h=650),
    "pool_cliente": dict(nombre="Cliente", x=20, y=790, w=1500, h=60),
}
LANES = {
    "lane_propietario": dict(nombre="Propietario", x=50, y=110, w=1470, h=330),
    "lane_empleado": dict(nombre="Empleado", x=50, y=440, w=1470, h=320),
}


def _evento(id_, tipo, cx, cy, nombre, carril, etiqueta):
    r = 14 if tipo == "fin" else 15
    return dict(id=id_, tipo=tipo, x=cx - r, y=cy - r, w=2 * r, h=2 * r, nombre=nombre, carril=carril, etiqueta=etiqueta)


def _tarea(id_, x, y, nombre, carril):
    return dict(id=id_, tipo="tarea", x=x, y=y, w=100, h=60, nombre=nombre, carril=carril)


def _compuerta(id_, cx, cy, nombre, carril, etiqueta=None):
    return dict(id=id_, tipo="compuerta", x=cx - 20, y=cy - 20, w=40, h=40, nombre=nombre, carril=carril, etiqueta=etiqueta)


P, E = "lane_propietario", "lane_empleado"
NODOS = [
    # Flujo A: abastecimiento
    _evento("inicio_pedido", "inicio_tiempo", 125, 370, "Día de pedido", P, (85, 391, 80, 28)),
    _tarea("t_revisar_estantes", 175, 340, "Revisar estantes y bodega", P),
    _tarea("t_consultar_registros", 310, 340, "Consultar cuaderno y hoja de cálculo", P),
    _compuerta("g_reponer", 460, 370, "¿Hay productos por reponer?", P, (412, 394, 96, 30)),
    _evento("fin_sin_pedido", "fin", 460, 285, "Sin pedido", P, (480, 278, 70, 16)),
    _tarea("t_pedido", 515, 340, "Hacer el pedido al proveedor", P),
    _evento("e_llega_mercancia", "intermedio_mensaje", 700, 520, "Llega la mercancía", E, (636, 541, 100, 16)),
    _tarea("t_recibir", 745, 490, "Recibir y verificar la mercancía", E),
    _tarea("t_ubicar", 880, 490, "Ubicar la mercancía en estantes y bodega", E),
    _tarea("t_anotar_entrada", 1015, 490, "Anotar la entrada en el cuaderno", E),
    _tarea("t_pasar_hoja", 1150, 340, "Pasar las entradas a la hoja de cálculo", P),
    _evento("fin_pedido", "fin", 1300, 370, "Mercancía registrada", P, (1250, 389, 100, 30)),
    # Flujo B: venta
    _evento("inicio_venta", "inicio_mensaje", 125, 680, "El cliente pide un producto", E, (72, 626, 106, 30)),
    _tarea("t_buscar", 175, 650, "Buscar el producto en estantes", E),
    _compuerta("g_existencia", 330, 680, "¿Hay existencia?", E, (288, 705, 84, 30)),
    _tarea("t_entregar", 380, 570, "Entregar el producto y cobrar", E),
    _evento("fin_venta", "fin", 535, 600, "Venta realizada", E, (488, 619, 94, 16)),
    _tarea("t_no_hay", 380, 650, "Informar que no hay el producto", E),
    _evento("fin_venta_perdida", "fin", 535, 680, "Venta perdida", E, (493, 699, 84, 16)),
    # Flujo C: control de vencimientos
    _evento("inicio_revision", "inicio_tiempo", 820, 175, "Revisión semanal", P, (770, 196, 100, 16)),
    _tarea("t_revisar_fechas", 870, 145, "Revisar fechas de vencimiento", P),
    _compuerta("g_hallazgo", 1040, 175, "¿Qué se encontró?", P, (972, 128, 64, 30)),
    _tarea("t_retirar", 1110, 145, "Retirar y desechar los vencidos", P),
    _tarea("t_anotar_baja", 1245, 145, "Anotar la baja en el cuaderno", P),
    _tarea("t_al_frente", 1110, 235, "Ubicar al frente los próximos a vencer", P),
    _compuerta("g_union", 1400, 175, "", P),
    _evento("fin_revision", "fin", 1465, 175, "Revisión terminada", P, (1416, 196, 100, 16)),
]

FLUJOS = [
    ("f1", "inicio_pedido", "t_revisar_estantes", [(140, 370), (175, 370)], "", None),
    ("f2", "t_revisar_estantes", "t_consultar_registros", [(275, 370), (310, 370)], "", None),
    ("f3", "t_consultar_registros", "g_reponer", [(410, 370), (440, 370)], "", None),
    ("f4", "g_reponer", "fin_sin_pedido", [(460, 350), (460, 299)], "No", (466, 324)),
    ("f5", "g_reponer", "t_pedido", [(480, 370), (515, 370)], "Sí", (497, 362)),
    ("f6", "t_pedido", "e_llega_mercancia", [(565, 400), (565, 520), (685, 520)], "", None),
    ("f7", "e_llega_mercancia", "t_recibir", [(715, 520), (745, 520)], "", None),
    ("f8", "t_recibir", "t_ubicar", [(845, 520), (880, 520)], "", None),
    ("f9", "t_ubicar", "t_anotar_entrada", [(980, 520), (1015, 520)], "", None),
    ("f10", "t_anotar_entrada", "t_pasar_hoja", [(1115, 520), (1200, 520), (1200, 400)], "", None),
    ("f11", "t_pasar_hoja", "fin_pedido", [(1250, 370), (1286, 370)], "", None),
    ("f12", "inicio_venta", "t_buscar", [(140, 680), (175, 680)], "", None),
    ("f13", "t_buscar", "g_existencia", [(275, 680), (310, 680)], "", None),
    ("f14", "g_existencia", "t_entregar", [(330, 660), (330, 600), (380, 600)], "Sí", (342, 632)),
    ("f15", "g_existencia", "t_no_hay", [(350, 680), (380, 680)], "No", (365, 672)),
    ("f16", "t_entregar", "fin_venta", [(480, 600), (521, 600)], "", None),
    ("f17", "t_no_hay", "fin_venta_perdida", [(480, 680), (521, 680)], "", None),
    ("f18", "inicio_revision", "t_revisar_fechas", [(835, 175), (870, 175)], "", None),
    ("f19", "t_revisar_fechas", "g_hallazgo", [(970, 175), (1020, 175)], "", None),
    ("f20", "g_hallazgo", "t_retirar", [(1060, 175), (1110, 175)], "Vencidos", (1085, 166)),
    ("f21", "g_hallazgo", "t_al_frente", [(1040, 195), (1040, 265), (1110, 265)], "Próximos a vencer", (1046, 226, "start")),
    ("f22", "g_hallazgo", "g_union", [(1040, 155), (1040, 128), (1400, 128), (1400, 155)], "Ninguno", (1077, 124)),
    ("f23", "t_retirar", "t_anotar_baja", [(1210, 175), (1245, 175)], "", None),
    ("f24", "t_anotar_baja", "g_union", [(1345, 175), (1380, 175)], "", None),
    ("f25", "t_al_frente", "g_union", [(1210, 265), (1400, 265), (1400, 195)], "", None),
    ("f26", "g_union", "fin_revision", [(1420, 175), (1451, 175)], "", None),
]

MENSAJES = [
    ("m1", "t_pedido", "pool_proveedor", [(565, 340), (565, 80)], "Pedido", (572, 96)),
    ("m2", "pool_proveedor", "e_llega_mercancia", [(700, 80), (700, 505)], "Mercancía y factura", (707, 96)),
    ("m3", "pool_cliente", "inicio_venta", [(125, 790), (125, 695)], "Solicitud", (132, 777)),
    ("m4", "t_no_hay", "pool_cliente", [(430, 710), (430, 790)], "No hay el producto", (437, 777)),
]

ANOTACIONES = [
    ("a_registros", 245, 140, 250, 44, "Los registros manuales no coinciden con lo que hay en estantes y bodega",
     "t_consultar_registros", [(330, 184), (352, 340)]),
    ("a_consulta", 90, 205, 230, 44, "Consultar una existencia obliga a ir al estante o a la bodega",
     "t_revisar_estantes", [(170, 249), (215, 340)]),
    ("a_entradas", 800, 585, 250, 44, "Las entradas no registran el lote ni la fecha de vencimiento",
     "t_anotar_entrada", [(1000, 585), (1050, 550)]),
    ("a_agotamiento", 600, 658, 240, 44, "El agotamiento no se registra: no queda evidencia de la demanda no atendida",
     "fin_venta_perdida", [(600, 680), (549, 680)]),
    ("a_vencimientos", 830, 255, 160, 58, "Revisión manual: algunos vencidos pasan desapercibidos",
     "t_revisar_fechas", [(920, 255), (920, 205)]),
]


def _icono_reloj(s, cx, cy):
    s.circulo(cx, cy, 9, "#ffffff", "#333333", 1.1)
    for i in range(12):
        a = i * math.pi / 6
        s.linea([(cx + 7 * math.cos(a), cy + 7 * math.sin(a)), (cx + 8.6 * math.cos(a), cy + 8.6 * math.sin(a))], grosor=0.8)
    s.linea([(cx, cy), (cx, cy - 6)], grosor=1.1)
    s.linea([(cx, cy), (cx + 4.5, cy + 1.5)], grosor=1.1)


def _icono_sobre(s, cx, cy, relleno="#ffffff"):
    s.rect(cx - 8, cy - 5.5, 16, 11, relleno, "#333333", 1.1)
    s.linea([(cx - 8, cy - 5.5), (cx, cy + 1), (cx + 8, cy - 5.5)], grosor=1.1)


def bpmn_svg():
    s = Svg(1540, 870, "BPMN del proceso actual de control de existencias y vencimientos")
    for pid, p in POOLS.items():
        s.rect(p["x"], p["y"], p["w"], p["h"], "#ffffff", "#333333", 1.5)
        if pid == "pool_tienda":
            s.rect(p["x"], p["y"], 30, p["h"], "#f3f3f3", "#333333", 1.5)
            s.texto(p["x"] + 20, p["y"] + p["h"] / 2, p["nombre"], 14, peso="bold", girar=-90)
        else:
            s.texto(p["x"] + p["w"] / 2, p["y"] + p["h"] / 2 + 5, p["nombre"], 14, peso="bold")
    for lane in LANES.values():
        s.rect(lane["x"], lane["y"], lane["w"], lane["h"], "none", "#333333", 1.2)
        s.rect(lane["x"], lane["y"], 30, lane["h"], "#fafafa", "#333333", 1.2)
        s.texto(lane["x"] + 20, lane["y"] + lane["h"] / 2, lane["nombre"], 13, peso="600", girar=-90)

    for a in ANOTACIONES:
        _, x, y, w, h, texto, _, puntos = a
        s.linea(puntos, "#777777", 1.2, "3 3")
        s.rect(x, y, w, h, "#fffdf5", "none", 0)
        s.linea([(x + 10, y), (x, y), (x, y + h), (x + 10, y + h)], "#777777", 1.3)
        s.lineas(x + 8, y + h / 2, partir(texto, w - 14, 11), 11, "start", color="#444444", cursiva=True)

    for fid, _, _, puntos, nombre, pos in FLUJOS:
        s.linea(puntos, "#333333", 1.4, fin="flecha")
        if nombre:
            s.etiqueta(pos[0], pos[1], nombre, 11, ancla=pos[2] if len(pos) > 2 else "middle", color="#333333")
    for mid, _, _, puntos, nombre, pos in MENSAJES:
        s.linea(puntos, "#333333", 1.2, "6 4", inicio="mensaje_inicio", fin="mensaje_fin")
        s.etiqueta(pos[0], pos[1], nombre, 11, ancla="start", color="#333333")

    for n in NODOS:
        x, y, w, h = n["x"], n["y"], n["w"], n["h"]
        cx, cy = x + w / 2, y + h / 2
        if n["tipo"] == "tarea":
            s.rect(x, y, w, h, AZUL_CLARO, AZUL, 1.5, radio=9)
            s.texto_en_caja(x, y, w, h, n["nombre"], 11.5, margen=6)
        elif n["tipo"] == "compuerta":
            s.poligono([(cx, y), (x + w, cy), (cx, y + h), (x, cy)], AMARILLO, OCRE, 1.5)
            s.linea([(cx - 7, cy - 7), (cx + 7, cy + 7)], OCRE, 2.4)
            s.linea([(cx - 7, cy + 7), (cx + 7, cy - 7)], OCRE, 2.4)
        elif n["tipo"].startswith("inicio"):
            s.circulo(cx, cy, w / 2, "#ffffff", VERDE, 1.8)
            if n["tipo"] == "inicio_tiempo":
                _icono_reloj(s, cx, cy)
            elif n["tipo"] == "inicio_mensaje":
                _icono_sobre(s, cx, cy)
        elif n["tipo"] == "intermedio_mensaje":
            s.circulo(cx, cy, w / 2, "#ffffff", "#333333", 1.3)
            s.circulo(cx, cy, w / 2 - 3, "#ffffff", "#333333", 1.3)
            _icono_sobre(s, cx, cy)
        elif n["tipo"] == "fin":
            s.circulo(cx, cy, w / 2, "#ffffff", ROJO, 3.4)
        if n.get("etiqueta") and n["nombre"]:
            lx, ly, lw, lh = n["etiqueta"]
            s.lineas(lx + lw / 2, ly + lh / 2, partir(n["nombre"], lw + 4, 11), 11, color="#333333")

    s.guardar("01-bpmn-proceso-actual")


def bpmn_xml():
    """BPMN 2.0 con información de diagrama (BPMNDI) para importarlo en Bizagi Modeler."""
    tipo_xml = {
        "tarea": "task",
        "compuerta": "exclusiveGateway",
        "inicio_tiempo": "startEvent",
        "inicio_mensaje": "startEvent",
        "intermedio_mensaje": "intermediateCatchEvent",
        "fin": "endEvent",
    }
    entrantes = {n["id"]: [] for n in NODOS}
    salientes = {n["id"]: [] for n in NODOS}
    for fid, origen, destino, *_ in FLUJOS:
        salientes[origen].append(fid)
        entrantes[destino].append(fid)

    x = ['<?xml version="1.0" encoding="UTF-8"?>']
    x.append(
        '<definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" '
        'xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI" '
        'xmlns:dc="http://www.omg.org/spec/DD/20100524/DC" '
        'xmlns:di="http://www.omg.org/spec/DD/20100524/DI" '
        'xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" '
        'id="def_proceso_actual" targetNamespace="http://inventario-abarrotes-pamplona/bpmn" '
        'exporter="generar_diagramas.py" exporterVersion="1.0">'
    )
    x.append('  <collaboration id="colaboracion_proceso_actual">')
    x.append('    <participant id="pool_proveedor" name="Proveedor"/>')
    x.append('    <participant id="pool_tienda" name="Tienda de abarrotes" processRef="proceso_actual"/>')
    x.append('    <participant id="pool_cliente" name="Cliente"/>')
    for mid, origen, destino, _, nombre, _ in MENSAJES:
        x.append(f'    <messageFlow id="{mid}" name="{escape(nombre)}" sourceRef="{origen}" targetRef="{destino}"/>')
    x.append("  </collaboration>")
    x.append('  <process id="proceso_actual" name="Control de existencias y vencimientos (proceso actual)" isExecutable="false">')
    x.append('    <laneSet id="carriles">')
    for lid, lane in LANES.items():
        x.append(f'      <lane id="{lid}" name="{lane["nombre"]}">')
        for n in NODOS:
            if n["carril"] == lid:
                x.append(f'        <flowNodeRef>{n["id"]}</flowNodeRef>')
        x.append("      </lane>")
    x.append("    </laneSet>")
    for n in NODOS:
        etiqueta = tipo_xml[n["tipo"]]
        nombre = f' name="{escape(n["nombre"])}"' if n["nombre"] else ""
        x.append(f'    <{etiqueta} id="{n["id"]}"{nombre}>')
        for f in entrantes[n["id"]]:
            x.append(f"      <incoming>{f}</incoming>")
        for f in salientes[n["id"]]:
            x.append(f"      <outgoing>{f}</outgoing>")
        if n["tipo"] == "inicio_tiempo":
            x.append(f'      <timerEventDefinition id="{n["id"]}_tiempo"/>')
        elif n["tipo"] in ("inicio_mensaje", "intermedio_mensaje"):
            x.append(f'      <messageEventDefinition id="{n["id"]}_mensaje"/>')
        x.append(f"    </{etiqueta}>")
    for fid, origen, destino, _, nombre, _ in FLUJOS:
        nombre_xml = f' name="{escape(nombre)}"' if nombre else ""
        x.append(f'    <sequenceFlow id="{fid}"{nombre_xml} sourceRef="{origen}" targetRef="{destino}"/>')
    for aid, *_, texto, destino, _ in ANOTACIONES:
        x.append(f'    <textAnnotation id="{aid}"><text>{escape(texto)}</text></textAnnotation>')
        x.append(f'    <association id="asoc_{aid}" sourceRef="{aid}" targetRef="{destino}"/>')
    x.append("  </process>")

    x.append('  <bpmndi:BPMNDiagram id="diagrama_proceso_actual" name="Proceso actual (general)">')
    x.append('    <bpmndi:BPMNPlane id="plano_proceso_actual" bpmnElement="colaboracion_proceso_actual">')

    def forma(id_, b, extra="", etiqueta=None):
        x.append(f'      <bpmndi:BPMNShape id="{id_}_di" bpmnElement="{id_}"{extra}>')
        x.append(f'        <dc:Bounds x="{b[0]}" y="{b[1]}" width="{b[2]}" height="{b[3]}"/>')
        if etiqueta:
            x.append(
                f'        <bpmndi:BPMNLabel><dc:Bounds x="{etiqueta[0]}" y="{etiqueta[1]}" '
                f'width="{etiqueta[2]}" height="{etiqueta[3]}"/></bpmndi:BPMNLabel>'
            )
        x.append("      </bpmndi:BPMNShape>")

    def borde(id_, puntos, etiqueta=None):
        x.append(f'      <bpmndi:BPMNEdge id="{id_}_di" bpmnElement="{id_}">')
        for px, py in puntos:
            x.append(f'        <di:waypoint x="{px}" y="{py}"/>')
        if etiqueta:
            x.append(
                f'        <bpmndi:BPMNLabel><dc:Bounds x="{etiqueta[0] - 25}" y="{etiqueta[1] - 12}" '
                f'width="50" height="16"/></bpmndi:BPMNLabel>'
            )
        x.append("      </bpmndi:BPMNEdge>")

    for pid, p in POOLS.items():
        forma(pid, (p["x"], p["y"], p["w"], p["h"]), ' isHorizontal="true"')
    for lid, lane in LANES.items():
        forma(lid, (lane["x"], lane["y"], lane["w"], lane["h"]), ' isHorizontal="true"')
    for n in NODOS:
        extra = ' isMarkerVisible="true"' if n["tipo"] == "compuerta" else ""
        forma(n["id"], (n["x"], n["y"], n["w"], n["h"]), extra, n.get("etiqueta"))
    for aid, ax, ay, aw, ah, *_ in ANOTACIONES:
        forma(aid, (ax, ay, aw, ah))
    for fid, _, _, puntos, nombre, pos in FLUJOS:
        borde(fid, puntos, pos if nombre else None)
    for mid, _, _, puntos, nombre, pos in MENSAJES:
        borde(mid, puntos)
    for aid, *_, puntos in ANOTACIONES:
        borde(f"asoc_{aid}", puntos)
    x.append("    </bpmndi:BPMNPlane>")
    x.append("  </bpmndi:BPMNDiagram>")
    x.append("</definitions>")
    with open(os.path.join(CARPETA, "proceso-actual.bpmn"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(x) + "\n")


# ================================================================ 2. Casos de uso


def _caso(s, cx, cy, rx, ry, ident, nombre, relleno=AZUL_CLARO, color=AZUL):
    s.elipse(cx, cy, rx, ry, relleno, color, 1.4)
    lineas = partir(nombre, 2 * rx - 34, 12)
    alto = 12 * 1.22
    y0 = cy - (len(lineas)) * alto / 2 + 2
    s.texto(cx, round(y0 + 3, 1), ident, 10.5, peso="bold", color=color)
    for i, l in enumerate(lineas):
        s.texto(cx, round(y0 + 3 + (i + 1) * alto, 1), l, 12)


def casos_de_uso():
    s = Svg(1350, 930, "Diagrama de casos de uso")
    s.rect(210, 45, 960, 862, "#fbfcfe", "#333333", 1.5)
    s.texto(690, 74, "Sistema web de control de existencias y vencimientos", 15, peso="bold")

    izquierda = [
        ("CU-01", "Iniciar y cerrar sesión"),
        ("CU-02", "Cambiar su contraseña"),
        ("CU-03", "Registrar entrada de mercancía"),
        ("CU-04", "Registrar venta"),
        ("CU-05", "Registrar baja"),
        ("CU-06", "Consultar existencias y lotes"),
        ("CU-07", "Consultar productos"),
        ("CU-08", "Consultar historial de movimientos"),
        ("CU-09", "Consultar alertas"),
        ("CU-10", "Ver reportes de existencias y próximos a vencer"),
    ]
    derecha = [
        ("CU-11", "Gestionar usuarios", 120),
        ("CU-12", "Gestionar categorías y proveedores", 200),
        ("CU-13", "Crear y editar productos", 280),
        ("CU-14", "Configurar el umbral de alertas", 360),
        ("CU-15", "Realizar la carga inicial", 440),
        ("CU-16", "Registrar ajuste de inventario", 600),
        ("CU-17", "Ver reportes de bajas e indicadores", 740),
    ]
    op = (128, 420)
    adm = (1247, 265)
    reloj = (1247, 835)
    # Primero las asociaciones y después los casos, para que ninguna línea quede encima de una elipse.
    for i, _ in enumerate(izquierda):
        s.linea([op, (420 - 118, 120 + i * 70)], "#555555", 1.1)
    for _, _, cy in derecha:
        s.linea([adm, (955 + 125, cy)], "#555555", 1.1)
    s.linea([reloj, (955 + 125, 850)], "#555555", 1.1)
    for i, (ident, nombre) in enumerate(izquierda):
        _caso(s, 420, 120 + i * 70, 118, 27, ident, nombre)
    for ident, nombre, cy in derecha:
        _caso(s, 955, cy, 125, 27, ident, nombre, NARANJA_CLARO, NARANJA)
    _caso(s, 955, 850, 125, 27, "CU-18", "Marcar lotes vencidos", GRIS_CLARO, GRIS)

    _caso(s, 690, 330, 90, 27, "CU-19", "Asignar lotes por FEFO", "#ffffff", AZUL)
    _caso(s, 690, 750, 90, 27, "CU-20", "Exportar a CSV", "#ffffff", AZUL)
    s.linea([(538, 330), (600, 330)], "#333333", 1.2, "6 4", fin="abierta")
    s.etiqueta(569, 322, "«include»", 10.5)
    s.linea([(600, 750), (538, 750)], "#333333", 1.2, "6 4", fin="abierta")
    s.etiqueta(569, 742, "«extend»", 10.5)
    s.linea([(778, 746), (832, 741)], "#333333", 1.2, "6 4", fin="abierta")
    s.etiqueta(805, 734, "«extend»", 10.5)
    s.linea([(830, 601), (538, 609)], "#333333", 1.2, "6 4", fin="abierta")
    s.etiqueta(690, 597, "«extend» (corregir un movimiento)", 10.5)
    _caso(s, 690, 680, 90, 27, "CU-21", "Registrar solicitud no atendida", "#ffffff", AZUL)
    s.linea([(600, 680), (538, 680)], "#333333", 1.2, "6 4", fin="abierta")
    s.etiqueta(569, 672, "«extend»", 10.5)

    actor(s, 110, 435, "Operador (empleado)", ancho=80)
    actor(s, 1265, 280, "Administrador (propietario)")
    actor(s, 1265, 850, "Reloj del sistema")
    s.linea([(1265, 229), (1265, 22), (110, 22), (110, 384)], "#333333", 1.3, fin="triangulo")
    s.etiqueta(690, 38, "El administrador hereda todos los casos de uso del operador", 11, fondo=False, color=GRIS)
    s.guardar("02-casos-de-uso")


# ================================================================ 3. Diagramas de flujo de datos (Gane y Sarson)


def entidad(s, x, y, w, h, nombre, duplicada=False, tam=13):
    s.rect(x + 5, y + 5, w, h, "#cfcfcf", "none", 0)
    s.rect(x, y, w, h, "#ffffff", "#333333", 1.5)
    s.texto_en_caja(x, y, w, h, nombre, tam, peso="600")
    if duplicada:
        s.linea([(x + w - 16, y + h), (x + w, y + h - 16)], grosor=1.3)


def proceso_gs(s, x, y, w, h, ident, nombre, tam=13):
    s.rect(x, y, w, h, AZUL_CLARO, AZUL, 1.6, radio=12)
    s.linea([(x, y + 24), (x + w, y + 24)], AZUL, 1.2)
    s.texto(x + w / 2, y + 17, ident, 12, peso="bold", color=AZUL)
    s.texto_en_caja(x, y + 24, w, h - 24, nombre, tam)


def almacen(s, x, y, w, ident, nombre, duplicado=False, tam=12.5):
    h = 34
    s.rect(x, y, w, h, "#fafafa", "none", 0)
    s.linea([(x + w, y), (x, y), (x, y + h), (x + w, y + h)], grosor=1.4)
    s.linea([(x + 40, y), (x + 40, y + h)], grosor=1.2)
    if duplicado:
        s.linea([(x + 9, y), (x + 9, y + h)], grosor=1.2)
    s.texto(x + (25 if duplicado else 20), y + h / 2 + 4, ident, 12, peso="bold")
    s.texto(x + 48, y + h / 2 + 4.5, nombre, tam, ancla="start")


def flecha_h(s, x1, x2, y, texto, tam=12):
    s.linea([(x1, y), (x2, y)], "#333333", 1.3, fin="flecha")
    if texto:
        s.etiqueta((x1 + x2) / 2, y - 6, texto, tam, fondo=False)


def flecha_v(s, x, y1, y2, texto, lado="derecha", doble=False, tam=11.5):
    s.linea([(x, y1), (x, y2)], "#333333", 1.3, inicio="flecha" if doble else None, fin="flecha")
    if texto:
        ym = (y1 + y2) / 2 + 4
        if lado == "derecha":
            s.etiqueta(x + 7, ym, texto, tam, ancla="start", fondo=False)
        else:
            s.etiqueta(x - 7, ym, texto, tam, ancla="end", fondo=False)


def dfd_contexto():
    s = Svg(1240, 500, "Diagrama de flujo de datos: nivel 0 (contexto)")
    entidad(s, 520, 30, 200, 64, "Reloj del sistema")
    proceso_gs(s, 480, 170, 280, 200, "0", "Sistema web de control de existencias y vencimientos", 15)
    entidad(s, 30, 215, 170, 110, "Operador (empleado)", tam=14)
    entidad(s, 1040, 215, 170, 110, "Administrador (propietario)", tam=14)
    flecha_v(s, 620, 94, 170, "fecha del día (tarea de las 00:05)", tam=12)
    izquierda = [
        (238, "credenciales de acceso", True),
        (266, "entradas, ventas y bajas", True),
        (294, "criterios de búsqueda y consulta", True),
        (322, "existencias, lotes, alertas y reportes", False),
    ]
    for y, texto, entra in izquierda:
        if entra:
            flecha_h(s, 200, 480, y, texto, 11.5)
        else:
            flecha_h(s, 480, 200, y, texto, 11.5)
    derecha = [
        (238, "datos de usuarios y del catálogo", True),
        (266, "ajustes, umbral y carga inicial (CSV)", True),
        (294, "reportes de bajas e indicadores PV/AG", False),
        (322, "archivos CSV y contraseñas temporales", False),
    ]
    for y, texto, entra in derecha:
        if entra:
            flecha_h(s, 1040, 760, y, texto, 11.5)
        else:
            flecha_h(s, 760, 1040, y, texto, 11.5)
    s.texto(620, 430, "El administrador también realiza todas las operaciones del operador.", 12, color=GRIS)
    s.texto(620, 452, "Notación de Gane y Sarson.", 12, color=GRIS)
    s.guardar("03-dfd-nivel-0")


def dfd_nivel1():
    s = Svg(1060, 1290, "Diagrama de flujo de datos: nivel 1")
    px, pw, ph = 390, 280, 90

    def fila(y, ident, nombre, izq=None, der=None, dup_izq=True, dup_der=True, nombre_der="Administrador"):
        proceso_gs(s, px, y, pw, ph, ident, nombre)
        if izq:
            entidad(s, 20, y + 10, 140, 70, "Operador", dup_izq)
            if izq[0]:
                flecha_h(s, 160, px, y + 34, izq[0], 11.5)
            if izq[1]:
                flecha_h(s, px, 160, y + 66, izq[1], 11.5)
        if der:
            entidad(s, 900, y + 10, 140, 70, nombre_der, dup_der)
            if der[0]:
                flecha_h(s, 900, px + pw, y + 34, der[0], 11.5)
            if der[1]:
                flecha_h(s, px + pw, 900, y + 66, der[1], 11.5)

    fila(30, "1.0", "Autenticar y gestionar usuarios", ("credenciales", "acceso según el perfil"),
         ("datos de usuarios", "contraseña temporal"), dup_izq=False, dup_der=False)
    almacen(s, 440, 150, 180, "D1", "Usuarios")
    flecha_v(s, 530, 120, 150, "consulta y guarda", doble=True)

    fila(220, "2.0", "Gestionar el catálogo: categorías, proveedores y productos", None,
         ("datos del catálogo", "listado del catálogo"))
    almacen(s, 440, 340, 180, "D2", "Catálogo")
    flecha_v(s, 530, 310, 340, "guarda")

    fila(410, "3.0", "Registrar movimientos: entradas, ventas FEFO, bajas, ajustes y carga inicial",
         ("entradas, ventas y bajas", "lotes afectados (FEFO)"),
         ("ajustes y carga inicial", "vista previa de la carga"))
    flecha_v(s, 530, 374, 410, "producto")
    almacen(s, 240, 540, 180, "D3", "Lotes")
    almacen(s, 440, 540, 180, "D4", "Movimientos")
    almacen(s, 640, 540, 200, "D5", "Eventos de agotamiento")
    flecha_v(s, 405, 500, 540, "lote y existencia", "izquierda", doble=True)
    flecha_v(s, 530, 500, 540, "movimiento")
    flecha_v(s, 655, 500, 540, "evento (disparador)")

    fila(610, "4.0", "Consultar existencias, productos, lotes e historial",
         ("búsqueda y filtros", "existencias, lotes e historial"))
    flecha_v(s, 405, 574, 610, "lotes", "izquierda")
    flecha_v(s, 530, 574, 610, "movimientos")
    almacen(s, 760, 638, 180, "D2", "Catálogo", duplicado=True)
    s.linea([(760, 655), (670, 655)], "#333333", 1.3, fin="flecha")
    s.etiqueta(715, 648, "productos", 11.5, fondo=False)

    fila(760, "5.0", "Generar alertas de stock y de vencimiento",
         ("consulta de alertas", "alertas y contador"), ("umbral de días", "alertas"))
    almacen(s, 240, 890, 180, "D2", "Catálogo", duplicado=True)
    almacen(s, 440, 890, 180, "D3", "Lotes", duplicado=True)
    almacen(s, 640, 890, 200, "D6", "Parámetros del sistema")
    flecha_v(s, 405, 890, 850, "productos", "izquierda")
    flecha_v(s, 530, 890, 850, "lotes")
    flecha_v(s, 655, 850, 890, "umbral", doble=True)

    fila(960, "6.0", "Generar reportes e indicadores PV y AG",
         ("tipo de reporte y rango", "existencias y próximos a vencer"),
         ("periodo y línea base", "bajas, indicadores y CSV"))
    flecha_v(s, 405, 924, 960, "productos", "izquierda")
    flecha_v(s, 530, 924, 960, "lotes")
    almacen(s, 440, 1090, 180, "D4", "Movimientos", duplicado=True)
    almacen(s, 640, 1090, 200, "D5", "Eventos de agotamiento", duplicado=True)
    flecha_v(s, 530, 1090, 1050, "movimientos")
    flecha_v(s, 655, 1090, 1050, "eventos")

    fila(1160, "7.0", "Marcar lotes vencidos", None, ("fecha del día (00:05)", None), nombre_der="Reloj del sistema",
         dup_der=False)
    almacen(s, 100, 1188, 180, "D3", "Lotes", duplicado=True)
    s.linea([(390, 1205), (280, 1205)], "#333333", 1.3, fin="flecha")
    s.etiqueta(335, 1197, "estado VENCIDO", 11.5, fondo=False)
    s.texto(530, 1278, "Una raya en la esquina de una entidad o junto al código de un almacén indica que está repetido.",
            11.5, color=GRIS)
    s.guardar("04-dfd-nivel-1")


# ================================================================ 4. Arquitectura


def arquitectura():
    s = Svg(1190, 640, "Arquitectura tecnológica del sistema")
    for x, w, titulo in ((20, 210, "Capa cliente"), (310, 600, "Servidor de aplicaciones"), (990, 180, "Servidor de base de datos")):
        s.rect(x, 50, w, 530, "#fcfcfc", "#888888", 1.2, radio=10, guiones="7 5")
        lineas = partir(titulo, w - 24, 15)
        for i, l in enumerate(lineas):
            s.texto(x + w / 2, 76 + i * 19, l, 15, peso="bold", color="#333333")

    s.rect(40, 130, 170, 110, "#ffffff", "#333333", 1.4, radio=8)
    s.texto(125, 160, "Navegador web", 14, peso="bold")
    s.lineas(125, 200, partir("Chrome o Edge en el computador o el teléfono de la tienda", 150, 12), 12, color=GRIS)
    s.rect(40, 290, 170, 160, "#ffffff", "#333333", 1.4, radio=8)
    s.texto(125, 318, "Interfaz", 14, peso="bold")
    s.lineas(125, 385, partir("Páginas HTML generadas en el servidor, Bootstrap 5.3, CSS y JavaScript. Diseño adaptable desde 360 px", 150, 12), 12, color=GRIS)

    s.rect(340, 100, 540, 50, "#ffffff", "#333333", 1.4, radio=8)
    s.texto(610, 130, "Proxy inverso Caddy: HTTPS con certificado de Let's Encrypt", 13)
    s.rect(340, 180, 540, 380, "#f7f9fc", AZUL, 1.8, radio=10)
    s.texto(610, 204, "Aplicación web Spring Boot 4.1 · Java 17 (monolito modular por capas)", 13.5, peso="bold", color=AZUL)

    s.rect(355, 222, 100, 322, "#fff5e6", NARANJA, 1.5, radio=8)
    s.texto(405, 246, "Seguridad", 13, peso="bold", color=NARANJA)
    s.lineas(405, 380, partir("Spring Security: inicio de sesión, perfiles ADMIN y OPERADOR, BCrypt, CSRF y sesión de 30 min", 86, 11.5), 11.5)

    capas = [
        ("Capa de presentación", "Vistas Thymeleaf (plantillas y fragmentos) con formato colombiano de fechas, cantidades y pesos"),
        ("Capa de control", "Controladores Spring MVC, formularios con Bean Validation y manejo global de errores"),
        ("Capa de lógica de negocio", "Servicios de movimientos, inventario FEFO, alertas, reportes y carga inicial; tarea diaria de vencimientos"),
        ("Capa de persistencia", "Repositorios Spring Data JPA, entidades JPA/Hibernate y migraciones Flyway"),
    ]
    for i, (titulo, detalle) in enumerate(capas):
        y = 222 + i * 82
        s.rect(470, y, 395, 70, "#ffffff", AZUL, 1.4, radio=8)
        s.texto(667, y + 21, titulo, 13, peso="bold", color=AZUL)
        s.lineas(667, y + 46, partir(detalle, 375, 11.5), 11.5, color="#333333")
        if i < 3:
            s.linea([(667, y + 70), (667, y + 82)], "#333333", 1.3, fin="flecha")

    cilindro(s, 1005, 200, 150, 230, "#ffffff")
    s.texto(1080, 250, "PostgreSQL 16", 14, peso="bold")
    s.lineas(1080, 330, ["8 tablas", "disparadores de", "inventario", "función de lotes", "vencidos", "fechas en UTC"], 12, color=GRIS)

    s.linea([(210, 185), (340, 125)], "#333333", 1.4, inicio="flecha", fin="flecha")
    s.etiqueta(262, 140, "HTTPS (443)", 11.5)
    s.linea([(610, 150), (610, 180)], "#333333", 1.4, inicio="flecha", fin="flecha")
    s.etiqueta(617, 170, "HTTP 8080", 11, ancla="start", fondo=False)
    s.linea([(865, 491), (940, 491), (940, 315), (1005, 315)], "#333333", 1.4, inicio="flecha", fin="flecha")
    s.etiqueta(960, 305, "JDBC (5432)", 11.5)
    s.texto(595, 612, "En el entorno local no hay proxy: el navegador entra por http://localhost:8080 y PostgreSQL corre en Docker (puerto 5433).",
            12, color=GRIS)
    s.guardar("05-arquitectura")


# ================================================================ 5. Paquetes


def paquete(s, x, y, w, h, nombre, clases, columnas=1, relleno="#ffffff", color="#333333", tam=11.5):
    tab = ancho_texto(nombre, 12.5) + 22
    s.rect(x, y - 22, tab, 22, relleno, color, 1.3)
    s.texto(x + 10, y - 6, nombre, 12.5, ancla="start", peso="bold", color=color)
    s.rect(x, y, w, h, relleno, color, 1.3)
    filas = math.ceil(len(clases) / columnas)
    ancho_col = (w - 20) / columnas
    for i, c in enumerate(clases):
        col, fil = divmod(i, filas)
        s.texto(x + 12 + col * ancho_col, y + 22 + fil * 17.5, c, tam, ancla="start")


def paquetes():
    s = Svg(1180, 910, "Diagrama de paquetes")
    raiz = "com.tienda.inventario"
    s.texto(20, 22, f"Paquetes Java de {raiz} y recursos principales", 13, ancla="start", color=GRIS)
    paquete(s, 20, 60, 270, 90, "config", ["SecurityConfig", "WebConfig", "TiempoConfig", "FormatoVista"])
    paquete(s, 810, 60, 350, 110, "templates (Thymeleaf)",
            ["auth", "dashboard", "movimientos", "existencias", "productos", "alertas", "reportes", "usuarios",
             "categorias", "proveedores", "configuracion", "carga", "error", "fragments"], 3, GRIS_CLARO)
    paquete(s, 20, 210, 270, 150, "security",
            ["UsuarioDetailsService", "UsuarioAutenticado", "AdministradorInicial", "CambioClaveObligatorioInterceptor",
             "IngresoExitosoHandler"])
    paquete(s, 330, 210, 440, 150, "controller",
            ["AuthController", "DashboardController", "UsuarioController", "CategoriaController", "ProveedorController",
             "ProductoController", "MovimientoController", "ExistenciaController", "AlertaController", "ReporteController",
             "ConfiguracionController", "CargaInicialController", "UsuarioActualAdvice"], 2, AZUL_CLARO, AZUL)
    paquete(s, 810, 210, 350, 150, "dto",
            ["form: EntradaForm, VentaForm, BajaForm,", "    AjusteForm, ProductoForm, UsuarioForm…",
             "vista: ExistenciaProductoDto, PlanSalidaDto,", "    AsignacionFefoDto, AlertaStockDto,",
             "    AlertaVencimientoDto, IndicadorSemanaDto…"])
    paquete(s, 330, 420, 440, 150, "service",
            ["UsuarioService", "CategoriaService", "ProveedorService", "ProductoService", "LoteService",
             "MovimientoService", "InventarioService", "AlertaService", "AgotamientoService", "ReporteService",
             "ConfiguracionService", "CargaInicialService", "Csv"], 2, AZUL_CLARO, AZUL)
    paquete(s, 810, 420, 350, 150, "exception",
            ["GlobalExceptionHandler", "NegocioException", "CampoInvalidoException", "ValidacionException",
             "RecursoNoEncontradoException", "ExistenciaInsuficienteException"])
    paquete(s, 20, 630, 270, 50, "scheduler", ["LoteVencimientoJob"])
    paquete(s, 330, 630, 440, 96, "repository",
            ["UsuarioRepository", "CategoriaRepository", "ProveedorRepository", "ProductoRepository", "LoteRepository",
             "MovimientoRepository", "EventoAgotamientoRepository", "ParametroSistemaRepository"], 2, AZUL_CLARO, AZUL)
    paquete(s, 810, 630, 350, 116, "resources/db",
            ["migration: V1__esquema_inicial.sql", "    V2__disparadores.sql, V3__datos_iniciales.sql",
             "    V4__solicitudes_no_atendidas.sql",
             "demo (solo perfil dev):", "    R__datos_de_demostracion.sql"], 1, GRIS_CLARO)
    paquete(s, 330, 790, 440, 96, "model",
            ["Usuario", "Rol", "Categoria", "Proveedor", "Producto", "UnidadMedida", "Lote", "EstadoLote", "Movimiento",
             "TipoMovimiento", "EventoAgotamiento", "ParametroSistema"], 3, AZUL_CLARO, AZUL)

    dep = dict(color="#333333", grosor=1.3, guiones="6 4", fin="abierta")
    s.linea([(155, 150), (155, 188)], **dep)
    s.linea([(330, 285), (290, 285)], **dep)
    s.linea([(770, 285), (810, 285)], **dep)
    s.linea([(700, 210), (700, 175), (985, 175), (985, 170)], **dep)
    s.etiqueta(750, 168, "renderiza", 11, fondo=False)
    s.linea([(550, 360), (550, 398)], **dep)
    s.linea([(740, 420), (740, 385), (950, 385), (950, 360)], **dep)
    s.linea([(155, 360), (155, 475), (330, 475)], **dep)
    s.linea([(770, 485), (810, 485)], **dep)
    s.linea([(155, 608), (155, 525), (330, 525)], **dep)
    s.linea([(550, 570), (550, 608)], **dep)
    s.linea([(550, 726), (550, 768)], **dep)
    s.linea([(770, 545), (790, 545), (790, 835), (770, 835)], **dep)
    s.linea([(770, 870), (985, 870), (985, 746)], **dep)
    s.etiqueta(880, 864, "valida el esquema", 11, fondo=False)
    s.linea([(30, 898), (70, 898)], **dep)
    s.texto(78, 902, "depende de", 11.5, ancla="start", color=GRIS)
    s.guardar("06-paquetes")


# ================================================================ 6. Despliegue


def despliegue():
    s = Svg(1230, 690, "Diagrama de despliegue")
    caja_3d(s, 30, 120, 220, 130, "dispositivo", "Computador o teléfono")
    s.rect(50, 168, 180, 56, "#ffffff", "#333333", 1.2)
    s.lineas(140, 196, ["Navegador web", "(Chrome o Edge)"], 12)

    caja_3d(s, 330, 70, 560, 580, "servidor", "Servidor en la nube (Linux + Docker Compose)", "#fbfbfb")
    contenedores = [
        (130, "caddy", ["caddy:2-alpine · proxy inverso", "HTTPS automático · puertos 80 y 443"]),
        (300, "app", ["inventario.jar (Spring Boot)", "JRE 17 · perfil prod · puerto 8080"]),
        (470, "db", ["postgres:16-alpine", "puerto 5432 solo en la red interna"]),
    ]
    for y, nombre, detalle in contenedores:
        caja_3d(s, 360, y, 250, 110, "contenedor", nombre, AZUL_CLARO, 8)
        s.lineas(485, y + 72, detalle, 11.5, color="#333333")
    cilindro(s, 680, 170, 180, 70)
    s.lineas(770, 212, ["volumen", "certificados-caddy"], 11.5)
    cilindro(s, 680, 500, 180, 80)
    s.lineas(770, 546, ["volumen", "datos-postgres-produccion"], 11.5)
    s.rect(670, 310, 200, 100, "#ffffff", "#333333", 1.2, radio=6)
    s.lineas(770, 360, ["Respaldo diario (cron)", "scripts/respaldo.sh", "pg_dump · se guardan 30 días"], 11.5)

    caja_3d(s, 960, 110, 230, 90, "servicio", "Let's Encrypt")
    s.texto(1075, 182, "emite el certificado HTTPS", 11.5, color=GRIS)
    caja_3d(s, 960, 270, 230, 150, "servicio", "GitHub")
    s.lineas(1075, 380, ["repositorio del código", "GitHub Actions: ./mvnw verify", "(pruebas con Testcontainers)"], 11.5, color=GRIS)
    caja_3d(s, 960, 500, 230, 130, "dispositivo", "Equipo de desarrollo")
    s.lineas(1075, 590, ["./mvnw spring-boot:run (perfil dev)", "PostgreSQL en Docker (puerto 5433)"], 11.5, color=GRIS)

    s.linea([(250, 185), (360, 185)], "#333333", 1.4)
    s.etiqueta(305, 178, "HTTPS 443", 11.5)
    s.linea([(485, 240), (485, 300)], "#333333", 1.4)
    s.etiqueta(492, 266, "HTTP 8080 (red interna)", 11.5, ancla="start", fondo=False)
    s.linea([(485, 410), (485, 470)], "#333333", 1.4)
    s.etiqueta(492, 436, "JDBC 5432", 11.5, ancla="start", fondo=False)
    s.linea([(610, 205), (680, 205)], "#333333", 1.2)
    s.linea([(610, 540), (680, 540)], "#333333", 1.2)
    s.linea([(670, 380), (640, 380), (640, 510), (610, 510)], "#333333", 1.2, "5 4", fin="abierta")
    s.etiqueta(645, 455, "pg_dump", 11, ancla="start", fondo=False)
    s.linea([(610, 150), (960, 150)], "#333333", 1.2, "5 4", fin="abierta")
    s.etiqueta(785, 143, "ACME: solicita el certificado", 11)
    s.linea([(960, 345), (890, 345)], "#333333", 1.2, "5 4", fin="abierta")
    s.etiqueta(925, 337, "despliega", 11)
    s.linea([(1075, 500), (1075, 420)], "#333333", 1.2, "5 4", fin="abierta")
    s.etiqueta(1082, 465, "git push", 11, ancla="start", fondo=False)
    s.texto(615, 678, "Despliegue: git pull y docker compose -f compose.produccion.yaml up -d --build (docs/PUESTA_EN_MARCHA.md).",
            12, color=GRIS)
    s.guardar("07-despliegue")


# ================================================================ 7. Modelo entidad-relación


def tabla(s, x, y, w, nombre, columnas):
    filas = {}
    s.rect(x, y, w, 28 + 20 * len(columnas) + 4, "#ffffff", AZUL, 1.5)
    s.rect(x, y, w, 28, AZUL, AZUL, 1.5)
    s.texto(x + w / 2, y + 19, nombre, 13.5, peso="bold", color="#ffffff")
    for i, (clave, col, tipo, restr) in enumerate(columnas):
        cy = y + 28 + 20 * i + 14
        if i % 2:
            s.rect(x + 1, cy - 14, w - 2, 20, "#f5f8fc", "none", 0)
        color = "#9A6B00" if clave == "PK" else ("#1565C0" if clave.startswith("FK") else GRIS)
        s.texto(x + 8, cy + 4, clave, 10.5, ancla="start", peso="bold", color=color)
        s.texto(x + 40, cy + 4, col, 12, ancla="start", peso="600" if clave == "PK" else "normal")
        s.texto(x + 196, cy + 4, tipo, 11.5, ancla="start", color="#333333")
        s.texto(x + w - 8, cy + 4, restr, 10.5, ancla="end", color=GRIS)
        filas[col] = cy
    return filas


def pata(s, x, y, dx, dy, tipo):
    """Notación pata de gallo. (x, y) toca la tabla; (dx, dy) apunta hacia fuera de ella."""
    px, py = -dy, dx

    def barra(d):
        cx, cy = x + dx * d, y + dy * d
        s.linea([(cx + px * 7, cy + py * 7), (cx - px * 7, cy - py * 7)], "#333333", 1.4)

    def circulo(d):
        s.circulo(x + dx * d, y + dy * d, 5, "#ffffff", "#333333", 1.3)

    def gallo():
        vx, vy = x + dx * 15, y + dy * 15
        for o in (-8, 0, 8):
            s.linea([(vx, vy), (x + px * o, y + py * o)], "#333333", 1.4)

    if tipo == "uno":
        barra(8)
        barra(14)
    elif tipo == "cero_uno":
        barra(8)
        circulo(20)
    elif tipo == "muchos":
        gallo()
    elif tipo == "cero_muchos":
        gallo()
        circulo(22)
    elif tipo == "uno_muchos":
        gallo()
        barra(19)


def modelo_er():
    s = Svg(1250, 1000, "Modelo entidad-relación (esquema físico)")
    tabla(s, 30, 40, 360, "categoria", [("PK", "id", "BIGINT", "IDENTITY"), ("", "nombre", "VARCHAR(60)", "NN UQ"), ("", "activa", "BOOLEAN", "NN")])
    tabla(s, 445, 40, 360, "producto", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("", "codigo", "VARCHAR(40)", "NN UQ"), ("", "nombre", "VARCHAR(120)", "NN"),
        ("FK", "categoria_id", "BIGINT", "NN"), ("FK", "proveedor_id", "BIGINT", ""), ("", "unidad_medida", "VARCHAR(5)", "NN CK"),
        ("", "stock_minimo", "NUMERIC(12,2)", "NN ≥ 0"), ("", "perecedero", "BOOLEAN", "NN"), ("", "alta_rotacion", "BOOLEAN", "NN"),
        ("", "precio_venta", "NUMERIC(12,0)", "≥ 0"), ("", "activo", "BOOLEAN", "NN")])
    tabla(s, 860, 110, 360, "proveedor", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("", "nombre", "VARCHAR(120)", "NN"), ("", "documento", "VARCHAR(30)", ""),
        ("", "telefono", "VARCHAR(30)", ""), ("", "contacto", "VARCHAR(120)", ""), ("", "activo", "BOOLEAN", "NN")])
    tabla(s, 30, 360, 360, "evento_agotamiento", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("FK", "producto_id", "BIGINT", "NN"), ("", "inicio", "TIMESTAMPTZ", "NN"),
        ("", "fin", "TIMESTAMPTZ", "≥ inicio"), ("", "solicitudes_no_atendidas", "INTEGER", "NN ≥ 0")])
    tabla(s, 445, 360, 360, "lote", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("FK", "producto_id", "BIGINT", "NN"), ("FK", "proveedor_id", "BIGINT", ""),
        ("", "codigo_lote", "VARCHAR(40)", ""), ("", "fecha_vencimiento", "DATE", ""), ("", "fecha_ingreso", "TIMESTAMPTZ", "NN"),
        ("", "cantidad_inicial", "NUMERIC(12,2)", "NN > 0"), ("", "cantidad_actual", "NUMERIC(12,2)", "NN ≥ 0"),
        ("", "costo_unitario", "NUMERIC(12,0)", "≥ 0"), ("", "estado", "VARCHAR(15)", "NN CK"), ("", "version", "BIGINT", "NN")])
    tabla(s, 30, 560, 360, "parametro_sistema", [
        ("PK", "clave", "VARCHAR(60)", ""), ("", "valor", "VARCHAR(255)", "NN"), ("", "descripcion", "VARCHAR(255)", "")])
    tabla(s, 445, 690, 360, "movimiento", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("FK", "lote_id", "BIGINT", "NN"), ("", "tipo", "VARCHAR(20)", "NN CK"),
        ("", "cantidad", "NUMERIC(12,2)", "NN > 0"), ("", "referencia", "UUID", "NN"), ("FK", "movimiento_origen_id", "BIGINT", ""),
        ("", "observacion", "VARCHAR(255)", "CK"), ("FK", "usuario_id", "BIGINT", "NN"), ("", "fecha_hora", "TIMESTAMPTZ", "NN")])
    tabla(s, 860, 700, 360, "usuario", [
        ("PK", "id", "BIGINT", "IDENTITY"), ("", "nombre_completo", "VARCHAR(120)", "NN"), ("", "username", "VARCHAR(40)", "NN UQ"),
        ("", "password_hash", "VARCHAR(100)", "NN"), ("", "rol", "VARCHAR(20)", "NN CK"), ("", "activo", "BOOLEAN", "NN"),
        ("", "debe_cambiar_clave", "BOOLEAN", "NN"), ("", "creado_en", "TIMESTAMPTZ", "NN")])

    def relacion(puntos, inicio, fin, etiqueta=None, pos=None):
        s.linea(puntos, "#333333", 1.4)
        (x0, y0), (x1, y1) = puntos[0], puntos[1]
        n = math.hypot(x1 - x0, y1 - y0)
        pata(s, x0, y0, (x1 - x0) / n, (y1 - y0) / n, inicio)
        (x0, y0), (x1, y1) = puntos[-1], puntos[-2]
        n = math.hypot(x1 - x0, y1 - y0)
        pata(s, x0, y0, (x1 - x0) / n, (y1 - y0) / n, fin)
        if etiqueta:
            s.etiqueta(pos[0], pos[1], etiqueta, 11, color=GRIS, cursiva=True)

    relacion([(390, 100), (445, 100)], "uno", "cero_muchos", "agrupa", (417, 92))
    relacion([(860, 180), (805, 180)], "cero_uno", "cero_muchos", "suministra", (832, 172))
    relacion([(1040, 258), (1040, 420), (805, 420)], "cero_uno", "cero_muchos", "entrega", (1000, 412))
    relacion([(625, 288), (625, 360)], "uno", "cero_muchos", "tiene", (652, 328))
    relacion([(445, 250), (415, 250), (415, 414), (390, 414)], "uno", "cero_muchos")
    relacion([(625, 608), (625, 690)], "uno", "uno_muchos", "registra", (662, 652))
    relacion([(860, 760), (805, 760)], "uno", "cero_muchos", "registra", (832, 752))
    relacion([(445, 740), (410, 740), (410, 820), (445, 820)], "cero_uno", "cero_muchos", "corrige", (380, 784))

    y = 935
    s.texto(30, y, "PK clave primaria · FK clave foránea · NN obligatorio · UQ único (usuario y categoría sin distinguir mayúsculas)"
            " · CK restricción de verificación · IDENTITY generada por la base", 11.5, ancla="start", color=GRIS)
    x = 30
    for tipo, texto in (("uno", "uno y solo uno"), ("cero_uno", "cero o uno"), ("uno_muchos", "uno o muchos"), ("cero_muchos", "cero o muchos")):
        s.linea([(x, y + 32), (x + 60, y + 32)], "#333333", 1.4)
        pata(s, x + 60, y + 32, -1, 0, tipo)
        s.texto(x + 70, y + 36, texto, 11.5, ancla="start")
        x += 220
    s.guardar("08-modelo-entidad-relacion")


# ================================================================ 8. Clases del dominio


def clase(s, x, y, w, nombre, atributos, estereotipo=None, relleno="#ffffff", color=AZUL):
    cab = 44 if estereotipo else 30
    h = cab + 18 * len(atributos) + 12 + (0 if estereotipo else 12)
    s.rect(x, y, w, h, relleno, color, 1.5)
    if estereotipo:
        s.texto(x + w / 2, y + 16, f"«{estereotipo}»", 11, color=GRIS)
        s.texto(x + w / 2, y + 34, nombre, 13.5, peso="bold")
    else:
        s.texto(x + w / 2, y + 20, nombre, 13.5, peso="bold")
    s.linea([(x, y + cab), (x + w, y + cab)], color, 1.2)
    for i, a in enumerate(atributos):
        s.texto(x + 10, y + cab + 18 + 18 * i, a, 12, ancla="start")
    if not estereotipo:
        yo = y + cab + 18 * len(atributos) + 12
        s.linea([(x, yo), (x + w, yo)], color, 1.2)
    return h


def clases():
    s = Svg(1180, 1110, "Diagrama de clases del dominio")
    clase(s, 30, 40, 320, "Categoria", ["- id: Long", "- nombre: String", "- activa: boolean"])
    clase(s, 430, 40, 320, "Producto", [
        "- id: Long", "- codigo: String", "- nombre: String", "- unidadMedida: UnidadMedida", "- stockMinimo: BigDecimal",
        "- perecedero: boolean", "- altaRotacion: boolean", "- precioVenta: BigDecimal", "- activo: boolean"])
    clase(s, 830, 60, 320, "Proveedor", ["- id: Long", "- nombre: String", "- documento: String", "- telefono: String",
                                         "- contacto: String", "- activo: boolean"])
    clase(s, 30, 330, 320, "EventoAgotamiento", ["- id: Long", "- inicio: Instant", "- fin: Instant",
                                                  "- solicitudesNoAtendidas: int"])
    clase(s, 430, 330, 320, "Lote", [
        "- id: Long", "- codigoLote: String", "- fechaVencimiento: LocalDate", "- fechaIngreso: Instant",
        "- cantidadInicial: BigDecimal", "- cantidadActual: BigDecimal", "- costoUnitario: BigDecimal",
        "- estado: EstadoLote", "- version: Long"])
    clase(s, 30, 520, 320, "ParametroSistema", ["- clave: String", "- valor: String", "- descripcion: String"])
    clase(s, 430, 640, 320, "Movimiento", ["- id: Long", "- tipo: TipoMovimiento", "- cantidad: BigDecimal",
                                           "- referencia: UUID", "- observacion: String", "- fechaHora: Instant"])
    clase(s, 830, 640, 320, "Usuario", ["- id: Long", "- nombreCompleto: String", "- username: String",
                                        "- passwordHash: String", "- rol: Rol", "- activo: boolean",
                                        "- debeCambiarClave: boolean", "- creadoEn: Instant"])
    enumeraciones = [
        (30, 200, "Rol", ["ADMIN", "OPERADOR"]),
        (260, 200, "UnidadMedida", ["UND", "KG", "LB", "L"]),
        (490, 230, "EstadoLote", ["VIGENTE", "AGOTADO", "VENCIDO", "DADO_DE_BAJA"]),
        (750, 400, "TipoMovimiento", ["ENTRADA", "SALIDA_VENTA", "BAJA_VENCIMIENTO", "BAJA_DANO", "BAJA_OTRO",
                                       "AJUSTE_POSITIVO", "AJUSTE_NEGATIVO"]),
    ]
    for x, w, nombre, literales in enumeraciones:
        clase(s, x, 880, w, nombre, literales, "enumeration", GRIS_CLARO, GRIS)

    def asociacion(puntos, mult_origen, mult_destino, rol, pos_rol, pos_mo, pos_md):
        s.linea(puntos, "#333333", 1.3, fin="abierta")
        s.texto(pos_mo[0], pos_mo[1], mult_origen, 12, ancla=pos_mo[2] if len(pos_mo) > 2 else "middle", peso="bold")
        s.texto(pos_md[0], pos_md[1], mult_destino, 12, ancla=pos_md[2] if len(pos_md) > 2 else "middle", peso="bold")
        if rol:
            s.texto(pos_rol[0], pos_rol[1], rol, 11.5, ancla=pos_rol[2] if len(pos_rol) > 2 else "middle", color=GRIS, cursiva=True)

    asociacion([(430, 95), (350, 95)], "*", "1", "categoria", (390, 115), (420, 88, "end"), (360, 88, "start"))
    asociacion([(750, 150), (830, 150)], "*", "0..1", "proveedor", (790, 170), (760, 143, "start"), (822, 143, "end"))
    asociacion([(590, 330), (590, 270)], "*", "1", "producto", (598, 302, "start"), (582, 322, "end"), (582, 284, "end"))
    asociacion([(750, 420), (990, 420), (990, 230)], "*", "0..1", "proveedor", (998, 330, "start"), (760, 412, "start"),
               (998, 246, "start"))
    asociacion([(590, 640), (590, 582)], "1..*", "1", "lote", (598, 614, "start"), (582, 632, "end"), (582, 596, "end"))
    asociacion([(750, 700), (830, 700)], "*", "1", "usuario", (790, 720), (760, 693, "start"), (822, 693, "end"))
    asociacion([(430, 690), (395, 690), (395, 760), (430, 760)], "*", "0..1", "movimientoOrigen", (388, 728, "end"),
               (420, 683, "end"), (420, 753, "end"))
    asociacion([(350, 380), (390, 380), (390, 200), (430, 200)], "*", "1", "producto", (384, 290, "end"),
               (360, 373, "start"), (422, 193, "end"))
    s.texto(30, 860, "Las enumeraciones se guardan como texto (VARCHAR) y las asociaciones son @ManyToOne de carga diferida (LAZY).",
            12, ancla="start", color=GRIS)
    s.guardar("09-clases-del-dominio")


# ================================================================ 9. Estados del lote


def estados_lote():
    s = Svg(1000, 660, "Diagrama de estados del lote")

    def estado(x, y, nombre, detalle, relleno=AZUL_CLARO, color=AZUL):
        s.rect(x, y, 190, 66, relleno, color, 1.6, radio=16)
        s.texto(x + 95, y + 25, nombre, 14, peso="bold", color=color)
        s.lineas(x + 95, y + 47, partir(detalle, 176, 11), 11, color="#333333")

    s.circulo(100, 313, 10, "#222222", "#222222")
    estado(200, 280, "VIGENTE", "con existencia; se puede vender")
    estado(640, 80, "AGOTADO", "en 0 por ventas o ajuste", "#f1f1f1", GRIS)
    estado(640, 280, "DADO_DE_BAJA", "en 0 por bajas", "#fdecea", ROJO)
    estado(640, 480, "VENCIDO", "fecha pasada; solo admite baja por vencimiento", NARANJA_CLARO, NARANJA)

    def transicion(puntos, texto, pos, ancla="middle"):
        s.linea(puntos, "#333333", 1.4, fin="flecha")
        s.etiqueta(pos[0], pos[1], texto, 11.5, ancla=ancla)

    transicion([(110, 313), (200, 313)], "", (0, 0))
    s.lineas(150, 270, ["registrar", "entrada"], 11.5)
    transicion([(260, 280), (260, 105), (640, 105)], "venta o ajuste negativo deja la existencia en 0", (450, 97))
    transicion([(640, 128), (320, 128), (320, 280)], "ajuste positivo (administrador)", (480, 145))
    transicion([(390, 303), (640, 303)], "baja que deja la existencia en 0", (515, 295))
    transicion([(640, 330), (390, 330)], "ajuste positivo (administrador)", (515, 349))
    transicion([(340, 346), (340, 513), (640, 513)], "tarea diaria 00:05 [vencimiento < hoy]", (490, 505))
    transicion([(735, 480), (735, 346)], "baja por vencimiento", (743, 418), "start")
    s.etiqueta(743, 434, "que deja la existencia en 0", 11.5, ancla="start")
    transicion([(215, 346), (215, 380), (255, 380), (255, 346)], "venta, baja o ajuste parcial", (235, 398))
    transicion([(830, 500), (870, 500), (870, 530), (830, 530)], "baja por vencimiento", (876, 512), "start")
    s.etiqueta(876, 528, "parcial", 11.5, ancla="start")
    s.rect(40, 575, 920, 62, "#fffdf5", "#bbbbbb", 1, radio=6)
    s.lineas(500, 606, partir("Los estados los cambia en la base de datos el disparador tg_movimiento_aplicar al registrar cada "
                              "movimiento; VENCIDO lo pone la función marcar_lotes_vencidos, que llama la tarea diaria. Un lote "
                              "vencido no participa en ventas aunque la tarea aún no haya corrido.", 890, 12), 12, color="#333333")
    s.guardar("10-estados-del-lote")


# ================================================================ 10. Secuencias


def secuencia(nombre, titulo, participantes, pasos, ancho, margen_derecho=0):
    n = len(participantes)
    paso_x = (ancho - 160) / (n - 1)
    xs = {clave: 80 + i * paso_x for i, (clave, _, _) in enumerate(participantes)}
    y = 120
    eventos = []
    marcos = []
    pila = []
    for p in pasos:
        tipo = p[0]
        if tipo in ("m", "r"):
            _, a, b, texto = p
            span = abs(xs[b] - xs[a])
            lineas = partir(texto, max(span - 16, 130), 11.5)
            y += 6 + 14 * len(lineas)
            eventos.append(("msg", tipo, a, b, lineas, y))
            y += 14
        elif tipo == "s":
            _, a, texto = p
            limite = paso_x - 60 if xs[a] < max(xs.values()) else margen_derecho - 10
            lineas = partir(texto, limite, 11.5)
            y += 10
            eventos.append(("self", a, lineas, y))
            y += max(30, 14 * len(lineas) + 8) + 8
        elif tipo == "nota":
            _, a, texto = p
            y += 6
            eventos.append(("nota", a, texto, y))
            y += 34
        elif tipo == "marco":
            _, clase_marco, condicion, desde, hasta = p
            y += 12
            pila.append([clase_marco, condicion, desde, hasta, y, [], len(pila)])
            y += 30
        elif tipo == "sep":
            y += 8
            pila[-1][5].append((y, p[1]))
            y += 24
        elif tipo == "fin":
            y += 8
            m = pila.pop()
            marcos.append((*m, y))
            y += 10
    alto = y + 40
    s = Svg(int(ancho + margen_derecho), int(alto), titulo)
    for clave, etiqueta, tipo in participantes:
        x = xs[clave]
        s.linea([(x, 96), (x, alto - 20)], "#999999", 1.1, "5 4")
        if tipo == "actor":
            s.circulo(x, 34, 9, "#ffffff", "#333333", 1.3)
            s.linea([(x, 43), (x, 66)], grosor=1.3)
            s.linea([(x - 14, 52), (x + 14, 52)], grosor=1.3)
            s.linea([(x - 11, 84), (x, 66), (x + 11, 84)], grosor=1.3)
            s.texto(x, 104, etiqueta, 12, peso="bold")
        else:
            w = max(ancho_texto(etiqueta, 12.5) + 20, 110)
            s.rect(x - w / 2, 46, w, 44, AZUL_CLARO, AZUL, 1.4, radio=4)
            s.lineas(x, 68, partir(etiqueta, w - 10, 12.5), 12.5, peso="bold", color=AZUL)
    for clase_marco, condicion, desde, hasta, y0, separadores, nivel, y1 in marcos:
        x0 = xs[desde] - 60 + nivel * 10
        x1 = xs[hasta] + 60 + margen_derecho * (1 if hasta == participantes[-1][0] else 0) - nivel * 10
        s.rect(x0, y0, x1 - x0, y1 - y0, "none", "#555555", 1.2)
        w = ancho_texto(clase_marco, 12) + 18
        s.poligono([(x0, y0), (x0 + w, y0), (x0 + w, y0 + 12), (x0 + w - 8, y0 + 20), (x0, y0 + 20)], "#eeeeee", "#555555", 1.1)
        s.texto(x0 + 8, y0 + 15, clase_marco, 12, ancla="start", peso="bold")
        s.texto(x0 + w + 8, y0 + 15, condicion, 11.5, ancla="start", color="#333333", cursiva=True)
        for ys, cond in separadores:
            s.linea([(x0, ys), (x1, ys)], "#555555", 1.1, "6 4")
            s.texto(x0 + 8, ys + 16, cond, 11.5, ancla="start", color="#333333", cursiva=True)
    for e in eventos:
        if e[0] == "msg":
            _, tipo, a, b, lineas, ym = e
            xa, xb = xs[a], xs[b]
            if tipo == "m":
                s.linea([(xa, ym), (xb, ym)], "#333333", 1.3, fin="flecha")
            else:
                s.linea([(xa, ym), (xb, ym)], "#333333", 1.2, "6 4", fin="abierta")
            xm = (xa + xb) / 2
            for i, l in enumerate(lineas):
                s.texto(xm, ym - 5 - (len(lineas) - 1 - i) * 14, l, 11.5)
        elif e[0] == "self":
            _, a, lineas, ym = e
            x = xs[a]
            alto_l = max(30, 14 * len(lineas) + 8)
            s.linea([(x, ym), (x + 36, ym), (x + 36, ym + alto_l), (x, ym + alto_l)], "#333333", 1.3, fin="flecha")
            for i, l in enumerate(lineas):
                s.texto(x + 44, ym + 13 + i * 14, l, 11.5, ancla="start")
        elif e[0] == "nota":
            _, a, texto, ym = e
            x = xs[a] + 10
            w = ancho_texto(texto, 11.5) + 24
            s.poligono([(x, ym), (x + w - 10, ym), (x + w, ym + 10), (x + w, ym + 26), (x, ym + 26)], "#fffbe6", "#b59a3a", 1.1)
            s.texto(x + 8, ym + 17, texto, 11.5, ancla="start")
    s.guardar(nombre)


def secuencia_venta():
    participantes = [
        ("op", "Operador", "actor"),
        ("nav", "Navegador", "objeto"),
        ("ctl", "MovimientoController", "objeto"),
        ("msv", "MovimientoService", "objeto"),
        ("isv", "InventarioService", "objeto"),
        ("lrp", "LoteRepository", "objeto"),
        ("mrp", "MovimientoRepository", "objeto"),
        ("bd", "PostgreSQL", "objeto"),
    ]
    pasos = [
        ("m", "op", "nav", "busca el producto y escribe la cantidad"),
        ("m", "nav", "ctl", "GET /movimientos/venta?producto=…&cantidad=…"),
        ("m", "ctl", "msv", "prepararVenta(q, productoId, cantidad)"),
        ("m", "msv", "isv", "planificarSalidaFefo(productoId, cantidad)"),
        ("m", "isv", "lrp", "lotesVendiblesEnOrdenFefo(productoId, hoy)"),
        ("m", "lrp", "bd", "SELECT lotes vigentes por fecha de vencimiento"),
        ("r", "bd", "lrp", "lotes"),
        ("r", "lrp", "isv", "List<Lote>"),
        ("r", "isv", "msv", "PlanSalidaDto: cuánto sale de cada lote"),
        ("r", "msv", "ctl", "VistaVenta"),
        ("r", "ctl", "nav", "página con la vista previa FEFO"),
        ("r", "nav", "op", "muestra qué lotes se descuentan"),
        ("m", "op", "nav", "confirma la venta"),
        ("m", "nav", "ctl", "POST /movimientos/venta (con token CSRF)"),
        ("m", "ctl", "msv", "registrarVenta(form, usuarioId)"),
        ("nota", "msv", "una transacción (@Transactional)"),
        ("m", "msv", "lrp", "bloquearLotesVendiblesEnOrdenFefo(productoId, hoy)"),
        ("m", "lrp", "bd", "SELECT … FOR UPDATE"),
        ("r", "bd", "lrp", "lotes bloqueados"),
        ("r", "lrp", "msv", "List<Lote>"),
        ("m", "msv", "isv", "planificar(lotes, cantidad)"),
        ("r", "isv", "msv", "PlanSalidaDto"),
        ("marco", "alt", "[la existencia no alcanza]", "op", "bd"),
        ("r", "msv", "ctl", "ExistenciaInsuficienteException"),
        ("r", "ctl", "nav", "redirección con el mensaje de error"),
        ("sep", "[hay existencia suficiente]"),
        ("marco", "loop", "[por cada lote del plan FEFO]", "msv", "bd"),
        ("m", "msv", "mrp", "save(SALIDA_VENTA, cantidad, referencia común)"),
        ("m", "mrp", "bd", "INSERT INTO movimiento"),
        ("s", "bd", "tg_movimiento_aplicar: descuenta el lote y lo deja AGOTADO si llega a 0"),
        ("s", "bd", "tg_lote_evento_agotamiento: abre un evento si el producto queda en 0"),
        ("fin",),
        ("r", "msv", "ctl", "VentaRegistrada"),
        ("r", "ctl", "nav", "redirección (302) con la confirmación"),
        ("r", "nav", "op", "muestra la venta registrada"),
        ("fin",),
    ]
    secuencia("11-secuencia-registrar-venta", "Diagrama de secuencia: registrar venta (FEFO)", participantes, pasos, 1250, 190)


def secuencia_entrada():
    participantes = [
        ("op", "Operador", "actor"),
        ("nav", "Navegador", "objeto"),
        ("ctl", "MovimientoController", "objeto"),
        ("msv", "MovimientoService", "objeto"),
        ("lrp", "LoteRepository", "objeto"),
        ("mrp", "MovimientoRepository", "objeto"),
        ("bd", "PostgreSQL", "objeto"),
    ]
    pasos = [
        ("m", "op", "nav", "completa producto, cantidad, vencimiento, lote, proveedor y costo"),
        ("m", "nav", "ctl", "POST /movimientos/entrada (con token CSRF)"),
        ("m", "ctl", "msv", "registrarEntrada(form, usuarioId)"),
        ("nota", "msv", "una transacción (@Transactional)"),
        ("s", "msv", "validarEntrada(form): fecha obligatoria si es perecedero, no anterior a hoy y proveedor activo"),
        ("marco", "alt", "[hay errores]", "op", "bd"),
        ("r", "msv", "ctl", "ValidacionException (campo → mensaje)"),
        ("r", "ctl", "nav", "formulario con el error de cada campo"),
        ("sep", "[datos válidos]"),
        ("m", "msv", "lrp", "save(lote con existencia 0)"),
        ("m", "lrp", "bd", "INSERT INTO lote"),
        ("m", "msv", "mrp", "save(ENTRADA por la cantidad inicial)"),
        ("m", "mrp", "bd", "INSERT INTO movimiento"),
        ("s", "bd", "tg_movimiento_aplicar: suma la cantidad y deja el lote VIGENTE"),
        ("s", "bd", "tg_lote_evento_agotamiento: cierra el agotamiento abierto del producto"),
        ("r", "msv", "ctl", "EntradaRegistrada"),
        ("r", "ctl", "nav", "redirección (302) con el lote creado"),
        ("r", "nav", "op", "muestra la confirmación"),
        ("fin",),
    ]
    secuencia("12-secuencia-registrar-entrada", "Diagrama de secuencia: registrar entrada", participantes, pasos, 1150, 190)


# ================================================================ 11. Navegación


def navegacion():
    s = Svg(1270, 840, "Mapa de navegación")

    def nodo(x, y, w, titulo, ruta, admin=False, h=48):
        relleno, color = (NARANJA_CLARO, NARANJA) if admin else ("#ffffff", AZUL)
        s.rect(x, y, w, h, relleno, color, 1.4, radio=8)
        s.texto(x + w / 2, y + 20, titulo + (" ★" if admin else ""), 12.5, peso="bold", color="#222222")
        s.texto(x + w / 2, y + 37, ruta, 11, color=GRIS)

    nodo(530, 20, 210, "Inicio de sesión", "/login (público)")
    nodo(870, 20, 210, "Aviso de privacidad", "/privacidad (público)")
    s.linea([(740, 44), (870, 44)], "#333333", 1.2, "5 4", fin="abierta")
    nodo(160, 110, 230, "Cambiar contraseña", "/cuenta/clave (obligatorio)")
    nodo(530, 140, 210, "Panel de inicio", "/  · alertas y resumen del día")
    s.linea([(635, 68), (635, 140)], "#333333", 1.4, fin="flecha")
    s.etiqueta(642, 104, "clave definitiva", 11, ancla="start", fondo=False, color=GRIS)
    s.linea([(530, 52), (275, 52), (275, 110)], "#333333", 1.3, "5 4", fin="flecha")
    s.etiqueta(400, 46, "clave temporal", 11, fondo=False, color=GRIS)
    s.linea([(390, 134), (460, 134), (460, 164), (530, 164)], "#333333", 1.3, fin="flecha")

    columnas = [
        ("Operación", False, [("Registrar venta", "/movimientos/venta", False),
                              ("Registrar entrada", "/movimientos/entrada", False),
                              ("Registrar baja", "/movimientos/baja", False)]),
        ("Consultas", False, [("Existencias", "/existencias", False),
                              ("Productos", "/productos", False),
                              ("Detalle y lotes FEFO", "/productos/{id}", False),
                              ("Alertas", "/alertas", False),
                              ("Historial de movimientos", "/movimientos", False)]),
        ("Reportes", False, [("Menú de reportes", "/reportes", False),
                             ("Existencias", "/reportes/existencias", False),
                             ("Próximos a vencer", "/reportes/proximos-a-vencer", False),
                             ("Bajas", "/reportes/bajas", True),
                             ("Indicadores PV y AG", "/reportes/indicadores", True)]),
        ("Administración", True, [("Usuarios", "/usuarios", True),
                                  ("Categorías", "/categorias", True),
                                  ("Proveedores", "/proveedores", True),
                                  ("Nuevo o editar producto", "/productos/nuevo", True),
                                  ("Configuración", "/configuracion", True),
                                  ("Ajustes de inventario", "/movimientos/ajustes", True),
                                  ("Carga inicial", "/carga-inicial", True)]),
        ("Cuenta", False, [("Cambiar contraseña", "/cuenta/clave", False),
                           ("Cerrar sesión", "/logout", False)]),
    ]
    s.linea([(635, 188), (635, 230)], "#333333", 1.4)
    xs = [20 + i * 250 for i in range(5)]
    s.linea([(xs[0] + 115, 230), (xs[-1] + 115, 230)], "#333333", 1.4)
    for x, (titulo, admin, hijos) in zip(xs, columnas):
        s.linea([(x + 115, 230), (x + 115, 250)], "#333333", 1.4, fin="flecha")
        relleno, color = (NARANJA, NARANJA) if admin else (AZUL, AZUL)
        s.rect(x, 250, 230, 38, relleno, color, 1.4, radio=8)
        s.texto(x + 115, 275, titulo + (" ★" if admin else ""), 14, peso="bold", color="#ffffff")
        ultimo = 0
        for i, (t, ruta, solo_admin) in enumerate(hijos):
            y = 310 + i * 66
            nodo(x + 24, y, 206, t, ruta, solo_admin)
            s.linea([(x + 10, y + 24), (x + 24, y + 24)], "#333333", 1.2)
            ultimo = y + 24
        s.linea([(x + 10, 288), (x + 10, ultimo)], "#333333", 1.2)

    s.rect(20, 790, 1230, 38, "#fafafa", "#cccccc", 1, radio=6)
    s.texto(635, 814, "★ solo administrador. En el teléfono, una barra inferior lleva a Inicio, Venta, Entrada y Alertas. "
                      "Desde una alerta de lote vencido se abre la baja ya diligenciada y desde el historial, «Corregir» abre el ajuste.",
            11.5, color="#333333")
    s.guardar("13-mapa-de-navegacion")


# ================================================================ 12. Integración continua


def integracion_continua():
    s = Svg(1240, 600, "Flujo de construcción e integración continua")

    def paso(x, y, w, h, numero, titulo, detalle, relleno=AZUL_CLARO, color=AZUL):
        s.rect(x, y, w, h, relleno, color, 1.5, radio=10)
        s.circulo(x + 18, y + 18, 12, color, color)
        s.texto(x + 18, y + 22.5, str(numero), 12, peso="bold", color="#ffffff")
        s.texto(x + 38, y + 23, titulo, 13, ancla="start", peso="bold", color=color)
        s.lineas(x + w / 2, y + (h + 34) / 2, partir(detalle, w - 20, 11.5), 11.5, color="#333333")

    paso(20, 40, 260, 100, 1, "Historia de usuario", "Issue en GitHub Projects con los RF que cubre y sus criterios de aceptación")
    paso(330, 40, 260, 100, 2, "Rama de trabajo", "feature/N-descripcion creada desde main; nunca se trabaja sobre main")
    paso(640, 40, 260, 100, 3, "Commits", "Conventional Commits en español: feat, fix, docs, test… con los RF en el mensaje")
    paso(950, 40, 270, 100, 4, "Pull request a main", "Plantilla con los RF que cierra, las pruebas y la verificación manual")
    for x1, x2 in ((280, 330), (590, 640), (900, 950)):
        s.linea([(x1, 90), (x2, 90)], "#333333", 1.5, fin="flecha")

    s.rect(860, 190, 360, 230, "#f6faf6", VERDE, 1.6, radio=10)
    s.circulo(878, 208, 12, VERDE, VERDE)
    s.texto(878, 212.5, "5", 12, peso="bold", color="#ffffff")
    s.texto(898, 213, "GitHub Actions: Compilar y probar", 13, ancla="start", peso="bold", color=VERDE)
    detalle = ["actions/checkout y JDK 17 (Temurin) con caché de Maven", "./mvnw -B -ntp verify:", "• compila el proyecto",
               "• 207 pruebas: unitarias, web y de integración", "• Testcontainers levanta PostgreSQL 16",
               "• JaCoCo exige ≥ 70 % de líneas en service", "Si algo falla, guarda los reportes de pruebas"]
    for i, l in enumerate(detalle):
        s.texto(878, 246 + i * 23, l, 11.5, ancla="start", color="#333333")
    s.linea([(1085, 140), (1085, 190)], "#333333", 1.5, fin="flecha")

    s.poligono([(720, 255), (790, 305), (720, 355), (650, 305)], AMARILLO, OCRE, 1.5)
    s.lineas(720, 305, ["¿Pasan las", "pruebas y la", "revisión?"], 11)
    s.linea([(860, 305), (790, 305)], "#333333", 1.5, fin="flecha")
    s.linea([(720, 255), (720, 165), (770, 165), (770, 140)], "#333333", 1.4, fin="flecha")
    s.etiqueta(712, 210, "No: se corrige en la misma rama", 11, ancla="end")
    paso(330, 255, 260, 100, 6, "Revisión y merge", "Otro integrante revisa el código; el responsable de calidad aprueba la integración")
    s.linea([(650, 305), (590, 305)], "#333333", 1.5, fin="flecha")
    s.etiqueta(620, 298, "Sí", 11.5)
    paso(20, 255, 260, 100, 7, "Despliegue", "git pull y docker compose -f compose.produccion.yaml up -d --build", "#fff5e6", NARANJA)
    s.linea([(330, 305), (280, 305)], "#333333", 1.5, fin="flecha")

    s.texto(20, 462, "Incrementos integrados en main", 13.5, ancla="start", peso="bold")
    hitos = [
        ("#1", "23/11", "Esqueleto e inicio de sesión"),
        ("#2", "29/11", "Esquema V1 y disparadores"),
        ("#3", "29/11", "Usuarios y catálogo (S1)"),
        ("#4", "29/11", "Productos y entradas (S2)"),
        ("#5", "30/11", "Ventas, bajas y alertas (S3)"),
        ("#6", "30/11", "Reportes y carga inicial (S4)"),
        ("#7", "30/11", "Cierre: ajustes, Docker y respaldo"),
        ("#8", "30/11", "Producción con HTTPS"),
        ("#9", "04/12", "Entorno local y datos de demostración"),
    ]
    s.linea([(40, 510), (1200, 510)], "#888888", 2)
    paso_x = (1155 - 85) / (len(hitos) - 1)
    for i, (pr, fecha, texto) in enumerate(hitos):
        x = 85 + i * paso_x
        s.circulo(x, 510, 7, AZUL, AZUL)
        s.texto(x, 496, f"PR {pr} · {fecha}", 11, peso="bold", color=AZUL)
        s.lineas(x, 545, partir(texto, 125, 11), 11, color="#333333")
    s.guardar("14-integracion-continua")


# ================================================================ PNG


def buscar_navegador():
    candidatos = [
        os.environ.get("CHROME", ""),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        shutil.which("google-chrome") or "",
        shutil.which("chromium") or "",
        shutil.which("msedge") or "",
    ]
    return next((c for c in candidatos if c and os.path.exists(c)), None)


def exportar_png(nombres):
    navegador = buscar_navegador()
    if not navegador:
        print("No se encontró Chrome ni Edge: solo se generaron los SVG.")
        return
    os.makedirs(os.path.join(CARPETA, "png"), exist_ok=True)
    for nombre in nombres:
        svg = os.path.join(CARPETA, "svg", nombre + ".svg")
        with open(svg, encoding="utf-8") as f:
            cabecera = f.read(300)
        ancho = int(cabecera.split('width="')[1].split('"')[0])
        alto = int(cabecera.split('height="')[1].split('"')[0])
        png = os.path.join(CARPETA, "png", nombre + ".png")
        subprocess.run(
            [
                navegador,
                "--headless=new",
                "--disable-gpu",
                "--hide-scrollbars",
                "--force-device-scale-factor=2",
                f"--window-size={ancho},{alto}",
                "--default-background-color=FFFFFFFF",
                f"--screenshot={png}",
                "file:///" + svg.replace("\\", "/"),
            ],
            check=True,
            capture_output=True,
        )
        print("PNG:", os.path.relpath(png, CARPETA))


DIAGRAMAS = {
    "01-bpmn-proceso-actual": bpmn_svg,
    "02-casos-de-uso": casos_de_uso,
    "03-dfd-nivel-0": dfd_contexto,
    "04-dfd-nivel-1": dfd_nivel1,
    "05-arquitectura": arquitectura,
    "06-paquetes": paquetes,
    "07-despliegue": despliegue,
    "08-modelo-entidad-relacion": modelo_er,
    "09-clases-del-dominio": clases,
    "10-estados-del-lote": estados_lote,
    "11-secuencia-registrar-venta": secuencia_venta,
    "12-secuencia-registrar-entrada": secuencia_entrada,
    "13-mapa-de-navegacion": navegacion,
    "14-integracion-continua": integracion_continua,
}


def main():
    solo = sys.argv[1:]
    nombres = [n for n in DIAGRAMAS if not solo or any(n.startswith(p) for p in solo)]
    for nombre in nombres:
        DIAGRAMAS[nombre]()
        print("SVG:", nombre)
    bpmn_xml()
    print("BPMN: proceso-actual.bpmn")
    exportar_png(nombres)


if __name__ == "__main__":
    main()
