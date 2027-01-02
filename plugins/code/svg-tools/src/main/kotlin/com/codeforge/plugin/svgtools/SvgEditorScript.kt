/**
 * Plugin: SVG-Studio – Zeichenfläche des grafischen Editors (HTML + JavaScript in der WebView). Das SVG liegt als echtes
 * DOM im Dokument: Auswählen, Verschieben, Größe ändern, Formen zeichnen (Rechteck, Ellipse, Linie, Stift, Text),
 * Eigenschaften und Verläufe setzen, Reihenfolge, Zoom (Knöpfe, zwei Finger) und Verschieben der Ansicht.
 * Skripte und Event-Attribute der Datei werden beim Laden entfernt. Rückmeldungen gehen über `cfm.*` an Kotlin.
 */
package com.codeforge.plugin.svgtools

internal object SvgEditorScript {
    /** Vollständige Seite des Editors; [background] ist die CSS-Hintergrundangabe. */
    fun page(background: String): String = """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
<style>
html,body{margin:0;height:100%;overflow:hidden;font-family:sans-serif}
#stage{position:absolute;left:0;top:0;right:0;bottom:0;overflow:hidden;touch-action:none;$background}
#pad{position:absolute;left:0;top:0;padding:48px}
#host>svg{display:block;background:transparent;overflow:visible}
#box{position:absolute;border:1.5px solid #4F8CFF;pointer-events:none;display:none;box-sizing:border-box}
#h{position:absolute;width:22px;height:22px;margin:-11px 0 0 -11px;border-radius:11px;background:#4F8CFF;border:2px solid #fff;display:none;box-sizing:border-box}
</style><style id="zoom"></style></head>
<body><div id="stage"><div id="pad"><div id="host"></div></div><div id="box"></div><div id="h"></div></div>
<script>
$SCRIPT
</script></body></html>
"""

    private const val SCRIPT = """
(function () {
  var NS = 'http://www.w3.org/2000/svg';
  var stage = document.getElementById('stage'), pad = document.getElementById('pad'), host = document.getElementById('host');
  var box = document.getElementById('box'), handle = document.getElementById('h'), zoomStyle = document.getElementById('zoom');
  var svg = null, sel = null, tool = 'select', zoom = 1, manualZoom = false, panX = 0, panY = 0, act = null, pointers = {}, pinch = null, seq = 0;
  var defaults = { fill: '#4285F4', stroke: 'none', strokeWidth: 2, fontSize: 32 };

  function report(name, value) { try { cfm[name](value); } catch (e) {} }
  function num(v, d) { var n = parseFloat(v); return isNaN(n) ? d : n; }
  function r2(n) { return Math.round(n * 100) / 100; }

  function strip(el) {
    var scripts = el.getElementsByTagName('script');
    for (var i = scripts.length - 1; i >= 0; i--) scripts[i].parentNode.removeChild(scripts[i]);
    var all = [el].concat(Array.prototype.slice.call(el.getElementsByTagName('*')));
    all.forEach(function (n) {
      for (var j = n.attributes.length - 1; j >= 0; j--) {
        var a = n.attributes[j].name;
        if (a.toLowerCase().indexOf('on') === 0) n.removeAttribute(a);
      }
    });
  }

  function load(text, keepView) {
    var doc = new DOMParser().parseFromString(text, 'image/svg+xml');
    var root = doc.documentElement;
    if (!root || root.nodeName.toLowerCase() !== 'svg' || doc.getElementsByTagName('parsererror').length) {
      report('error', 'Das SVG ist nicht gültig – im Code-Reiter korrigieren.');
      return;
    }
    strip(root);
    var selPath = sel ? pathOf(sel) : null;
    host.innerHTML = '';
    svg = document.importNode(root, true);
    host.appendChild(svg);
    if (!svg.getAttribute('viewBox')) {
      var w = num(svg.getAttribute('width'), 300), h = num(svg.getAttribute('height'), 150);
      svg.setAttribute('viewBox', '0 0 ' + w + ' ' + h);
    }
    if (keepView) applyZoom(); else fit();
    select(selPath ? byPath(selPath) : null);
  }

  function pathOf(el) { var p = []; while (el && el !== svg) { p.unshift(Array.prototype.indexOf.call(el.parentNode.children, el)); el = el.parentNode; } return p; }
  function byPath(p) { var el = svg; for (var i = 0; i < p.length && el; i++) el = el.children[p[i]]; return el && el !== svg ? el : null; }

  function vb() { return svg.viewBox.baseVal; }
  function applyZoom() {
    var v = vb();
    zoomStyle.textContent = '#host>svg{width:' + (v.width * zoom) + 'px;height:' + (v.height * zoom) + 'px}';
    pad.style.transform = 'translate(' + panX + 'px,' + panY + 'px)';
    drawUi();
    report('zoom', String(Math.round(zoom * 100)));
  }
  function fit() {
    var r = stage.getBoundingClientRect(), v = vb();
    manualZoom = false;
    // Noch ohne Größe (WebView nicht ausgelegt): beim nächsten resize einpassen.
    if (r.width < 8 || r.height < 8) { applyZoom(); return; }
    zoom = Math.max(0.02, Math.min((r.width - 96) / v.width, (r.height - 96) / v.height));
    panX = (r.width - v.width * zoom - 96) / 2; panY = (r.height - v.height * zoom - 96) / 2;
    applyZoom();
  }
  function zoomAt(factor, cx, cy) {
    manualZoom = true;
    var nz = Math.max(0.02, Math.min(zoom * factor, 64)), k = nz / zoom;
    panX = cx - (cx - panX) * k; panY = cy - (cy - panY) * k; zoom = nz; applyZoom();
  }

  function selectable(t) {
    if (!svg || !t || t === svg || !svg.contains(t)) return null;
    while (t.parentNode && t.parentNode !== svg && (t.nodeName === 'tspan' || t.nodeName === 'textPath')) t = t.parentNode;
    if (t.getAttribute && t.getAttribute('data-frame-bg') !== null && t.parentNode !== svg) t = t.parentNode;
    var name = t.nodeName.toLowerCase();
    if (name === 'defs' || name === 'stop' || name === 'lineargradient' || name === 'radialgradient' || name === 'style') return null;
    return t;
  }

  function drawUi() {
    if (!sel || !svg || !sel.isConnected) { box.style.display = 'none'; handle.style.display = 'none'; return; }
    var r = sel.getBoundingClientRect(), s = stage.getBoundingClientRect();
    box.style.display = 'block';
    box.style.left = (r.left - s.left - 2) + 'px'; box.style.top = (r.top - s.top - 2) + 'px';
    box.style.width = (r.width + 4) + 'px'; box.style.height = (r.height + 4) + 'px';
    handle.style.display = 'block';
    handle.style.left = (r.right - s.left + 2) + 'px'; handle.style.top = (r.bottom - s.top + 2) + 'px';
  }

  function attr(el, name) {
    var v = el.getAttribute(name);
    var st = el.style && el.style.getPropertyValue(name);
    return st || v || '';
  }
  function gradientInfo(el) {
    var m = /url\(\s*['"]?#([^'")\s]+)/.exec(attr(el, 'fill'));
    if (!m) return null;
    var g = svg.getElementById ? svg.getElementById(m[1]) : svg.querySelector('#' + m[1]);
    if (!g) return null;
    var stops = g.getElementsByTagName('stop');
    if (stops.length < 2) return null;
    var c = function (s) { return s.getAttribute('stop-color') || (s.style && s.style.getPropertyValue('stop-color')) || '#000000'; };
    var x1 = num(g.getAttribute('x1'), 0), y1 = num(g.getAttribute('y1'), 0), x2 = num(g.getAttribute('x2'), 1), y2 = num(g.getAttribute('y2'), 0);
    var angle = Math.round(Math.atan2(y2 - y1, x2 - x1) * 180 / Math.PI);
    return { type: g.nodeName.toLowerCase().indexOf('radial') >= 0 ? 'radial' : 'linear', c1: c(stops[0]), c2: c(stops[stops.length - 1]), angle: angle };
  }
  function frameBg(el) {
    if (!el || el.getAttribute('data-frame') === null) return null;
    return el.querySelector(':scope > [data-frame-bg]');
  }
  function select(el) {
    sel = el;
    drawUi();
    if (!el) { report('selected', ''); return; }
    var info = {
      tag: el.nodeName, id: el.getAttribute('id') || '', fill: attr(frameBg(el) || el, 'fill'), stroke: attr(el, 'stroke'),
      strokeWidth: attr(el, 'stroke-width'), opacity: attr(el, 'opacity'), rx: el.getAttribute('rx') || '',
      fontSize: attr(el, 'font-size'), text: el.nodeName === 'text' ? el.textContent : '', gradient: gradientInfo(el),
      canParent: !!(el.parentNode && el.parentNode !== svg),
      frame: el.getAttribute('data-frame') || '',
      box: bboxOf(el)
    };
    report('selected', JSON.stringify(info));
  }

  function bboxOf(el) {
    var n = el.nodeName;
    if (n === 'svg' || n === 'rect' || n === 'image') return { x: num(el.getAttribute('x'), 0), y: num(el.getAttribute('y'), 0), w: num(el.getAttribute('width'), 0), h: num(el.getAttribute('height'), 0) };
    try { var b = el.getBBox(); return { x: r2(b.x), y: r2(b.y), w: r2(b.width), h: r2(b.height) }; } catch (e) { return null; }
  }
  function setGeom(x, y, w, h) {
    if (!sel) return;
    var n = sel.nodeName;
    if (n === 'svg' || n === 'rect' || n === 'image') { sel.setAttribute('x', r2(x)); sel.setAttribute('y', r2(y)); sel.setAttribute('width', r2(Math.max(1, w))); sel.setAttribute('height', r2(Math.max(1, h))); }
    else if (n === 'ellipse') { sel.setAttribute('cx', r2(x + w / 2)); sel.setAttribute('cy', r2(y + h / 2)); sel.setAttribute('rx', r2(Math.max(0.5, w / 2))); sel.setAttribute('ry', r2(Math.max(0.5, h / 2))); }
    else if (n === 'circle') { var rr = Math.max(0.5, Math.min(w, h) / 2); sel.setAttribute('cx', r2(x + rr)); sel.setAttribute('cy', r2(y + rr)); sel.setAttribute('r', r2(rr)); }
    else { var b = sel.getBBox(); moveBy(sel, snapshot(sel), x - b.x, y - b.y); }
    if (n === 'svg') growViewBox();
    applyZoom(); commit(); select(sel);
  }
  function standalone(el) {
    var f = el.cloneNode(true);
    f.removeAttribute('x'); f.removeAttribute('y'); f.removeAttribute('data-frame');
    f.setAttribute('xmlns', NS);
    var w = el.getAttribute('width'), h = el.getAttribute('height');
    if (!f.getAttribute('viewBox')) f.setAttribute('viewBox', '0 0 ' + w + ' ' + h);
    var defs = svg.querySelector(':scope > defs');
    if (defs) f.insertBefore(defs.cloneNode(true), f.firstChild);
    return new XMLSerializer().serializeToString(f).replace(/ xmlns="http:\/\/www.w3.org\/1999\/xhtml"/g, '') + '\n';
  }

  function serialize() {
    var text = new XMLSerializer().serializeToString(svg);
    return text.replace(/ xmlns="http:\/\/www.w3.org\/1999\/xhtml"/g, '') + '\n';
  }
  function commit() { report('changed', serialize()); drawUi(); }

  function toLocal(e, el) {
    var pt = svg.createSVGPoint(); pt.x = e.clientX; pt.y = e.clientY;
    var ctm = (el || svg).getScreenCTM();
    return ctm ? pt.matrixTransform(ctm.inverse()) : pt;
  }

  var MOVE_ATTRS = { svg: ['x', 'y'], rect: ['x', 'y'], image: ['x', 'y'], use: ['x', 'y'], circle: ['cx', 'cy'], ellipse: ['cx', 'cy'], line: ['x1', 'y1', 'x2', 'y2'], text: ['x', 'y'] };
  function snapshot(el) {
    var s = { transform: el.getAttribute('transform') || '', attrs: {} };
    for (var i = 0; i < el.attributes.length; i++) s.attrs[el.attributes[i].name] = el.attributes[i].value;
    return s;
  }
  function moveBy(el, snap, dx, dy) {
    var names = MOVE_ATTRS[el.nodeName];
    var simple = names && !snap.transform && names.every(function (n) { return !isNaN(parseFloat(snap.attrs[n] || '0')) && String(snap.attrs[n] || '0').indexOf(' ') < 0; });
    if (simple) {
      names.forEach(function (n, i) { el.setAttribute(n, r2(num(snap.attrs[n], 0) + (i % 2 === 0 ? dx : dy))); });
    } else {
      el.setAttribute('transform', ('translate(' + r2(dx) + ' ' + r2(dy) + ') ' + snap.transform).trim());
    }
  }
  function resize(el, snap, p, start) {
    var n = el.nodeName;
    if ((n === 'rect' || n === 'image' || n === 'svg') && !snap.transform) {
      el.setAttribute('width', r2(Math.max(1, p.x - num(snap.attrs.x, 0))));
      el.setAttribute('height', r2(Math.max(1, p.y - num(snap.attrs.y, 0))));
    } else if (n === 'circle' && !snap.transform) {
      el.setAttribute('r', r2(Math.max(1, Math.max(Math.abs(p.x - num(snap.attrs.cx, 0)), Math.abs(p.y - num(snap.attrs.cy, 0))))));
    } else if (n === 'ellipse' && !snap.transform) {
      el.setAttribute('rx', r2(Math.max(1, Math.abs(p.x - num(snap.attrs.cx, 0)))));
      el.setAttribute('ry', r2(Math.max(1, Math.abs(p.y - num(snap.attrs.cy, 0)))));
    } else if (n === 'line' && !snap.transform) {
      el.setAttribute('x2', r2(p.x)); el.setAttribute('y2', r2(p.y));
    } else {
      var b = start.bbox, sx = Math.max(0.01, (p.x - b.x) / Math.max(b.width, 0.01)), sy = Math.max(0.01, (p.y - b.y) / Math.max(b.height, 0.01));
      el.setAttribute('transform', (snap.transform + ' translate(' + r2(b.x) + ' ' + r2(b.y) + ') scale(' + r2(sx) + ' ' + r2(sy) + ') translate(' + r2(-b.x) + ' ' + r2(-b.y) + ')').trim());
    }
  }

  function styleNew(el, filled) {
    if (filled) el.setAttribute('fill', defaults.fill); else el.setAttribute('fill', 'none');
    var stroke = filled ? defaults.stroke : (defaults.stroke === 'none' ? defaults.fill : defaults.stroke);
    if (stroke && stroke !== 'none') { el.setAttribute('stroke', stroke); el.setAttribute('stroke-width', defaults.strokeWidth); }
    if (!filled) { el.setAttribute('stroke-linecap', 'round'); el.setAttribute('stroke-linejoin', 'round'); }
  }
  function frameAt(e) {
    var frames = svg.querySelectorAll('svg[data-frame]');
    for (var i = frames.length - 1; i >= 0; i--) {
      var r = frames[i].getBoundingClientRect();
      if (e.clientX >= r.left && e.clientX <= r.right && e.clientY >= r.top && e.clientY <= r.bottom) return frames[i];
    }
    return null;
  }
  function frameInfo() {
    return Array.prototype.map.call(svg.querySelectorAll('svg[data-frame]'), function (f) {
      return { name: f.getAttribute('data-frame'), x: num(f.getAttribute('x'), 0), y: num(f.getAttribute('y'), 0),
        w: num(f.getAttribute('width'), 0), h: num(f.getAttribute('height'), 0) };
    });
  }
  function newFrame(name, x, y, w, h, fill) {
    var f = document.createElementNS(NS, 'svg');
    f.setAttribute('data-frame', name); f.setAttribute('x', r2(x)); f.setAttribute('y', r2(y));
    f.setAttribute('width', r2(w)); f.setAttribute('height', r2(h)); f.setAttribute('overflow', 'hidden');
    var bg = document.createElementNS(NS, 'rect');
    bg.setAttribute('data-frame-bg', ''); bg.setAttribute('width', '100%'); bg.setAttribute('height', '100%'); bg.setAttribute('fill', fill || '#FFFFFF');
    f.appendChild(document.createTextNode('\n    ')); f.appendChild(bg); f.appendChild(document.createTextNode('\n  '));
    svg.appendChild(document.createTextNode('  ')); svg.appendChild(f); svg.appendChild(document.createTextNode('\n'));
    return f;
  }
  function growViewBox() {
    var v = vb(), maxX = v.x + v.width, maxY = v.y + v.height;
    frameInfo().forEach(function (f) { maxX = Math.max(maxX, f.x + f.w + 80); maxY = Math.max(maxY, f.y + f.h + 80); });
    if (maxX > v.x + v.width || maxY > v.y + v.height) svg.setAttribute('viewBox', v.x + ' ' + v.y + ' ' + r2(maxX - v.x) + ' ' + r2(maxY - v.y));
  }
  function create(name, p, parent) {
    var el = document.createElementNS(NS, name);
    if (name === 'rect') { el.setAttribute('x', r2(p.x)); el.setAttribute('y', r2(p.y)); el.setAttribute('width', 1); el.setAttribute('height', 1); styleNew(el, true); }
    if (name === 'ellipse') { el.setAttribute('cx', r2(p.x)); el.setAttribute('cy', r2(p.y)); el.setAttribute('rx', 1); el.setAttribute('ry', 1); styleNew(el, true); }
    if (name === 'line') { el.setAttribute('x1', r2(p.x)); el.setAttribute('y1', r2(p.y)); el.setAttribute('x2', r2(p.x)); el.setAttribute('y2', r2(p.y)); styleNew(el, false); }
    if (name === 'path') { el.setAttribute('d', 'M' + r2(p.x) + ' ' + r2(p.y)); styleNew(el, false); }
    if (name === 'text') {
      el.setAttribute('x', r2(p.x)); el.setAttribute('y', r2(p.y)); el.setAttribute('font-family', 'sans-serif');
      el.setAttribute('font-size', defaults.fontSize); el.setAttribute('fill', defaults.fill === 'none' ? '#000000' : defaults.fill); el.textContent = 'Text';
    }
    var host = parent || svg;
    host.appendChild(document.createTextNode('  '));
    host.appendChild(el);
    host.appendChild(document.createTextNode('\n'));
    return el;
  }

  function stagePoint(e) { var s = stage.getBoundingClientRect(); return { x: e.clientX - s.left, y: e.clientY - s.top }; }

  stage.addEventListener('pointerdown', function (e) {
    if (!svg) return;
    pointers[e.pointerId] = stagePoint(e);
    stage.setPointerCapture(e.pointerId);
    var ids = Object.keys(pointers);
    if (ids.length === 2) {
      var a = pointers[ids[0]], b = pointers[ids[1]];
      pinch = { d: Math.hypot(a.x - b.x, a.y - b.y), cx: (a.x + b.x) / 2, cy: (a.y + b.y) / 2 };
      if (act && act.created) { act.el.parentNode.removeChild(act.el); }
      act = null; return;
    }
    if (ids.length > 2) return;
    if (e.target === handle && sel) {
      act = { kind: 'resize', el: sel, snap: snapshot(sel), bbox: sel.getBBox(), ctm: sel.parentNode };
      return;
    }
    if (tool === 'select') {
      var hit = selectable(e.target);
      if (hit) {
        if (hit !== sel) select(hit);
        act = { kind: 'move', el: hit, snap: snapshot(hit), start: toLocal(e, hit.parentNode), moved: false };
      } else {
        select(null);
        act = { kind: 'pan', x: e.clientX, y: e.clientY, px: panX, py: panY };
      }
      return;
    }
    if (tool === 'frame') {
      var fp = toLocal(e, svg);
      var fr = newFrame('Frame ' + (frameInfo().length + 1), fp.x, fp.y, 1, 1);
      act = { kind: 'frame', el: fr, start: fp, created: true };
      return;
    }
    var frame = frameAt(e);
    var p = toLocal(e, frame || svg);
    var name = { rect: 'rect', ellipse: 'ellipse', line: 'line', pen: 'path', text: 'text' }[tool];
    var el = create(name, p, frame);
    act = { kind: 'draw', el: el, start: p, created: true, points: [p], space: frame || svg };
    if (tool === 'text') { act = null; select(el); commit(); setTool('select'); }
  });

  stage.addEventListener('pointermove', function (e) {
    if (!(e.pointerId in pointers)) return;
    pointers[e.pointerId] = stagePoint(e);
    var ids = Object.keys(pointers);
    if (pinch && ids.length === 2) {
      var a = pointers[ids[0]], b = pointers[ids[1]];
      var d = Math.hypot(a.x - b.x, a.y - b.y), cx = (a.x + b.x) / 2, cy = (a.y + b.y) / 2;
      panX += cx - pinch.cx; panY += cy - pinch.cy;
      zoomAt(d / Math.max(pinch.d, 1), cx, cy);
      pinch = { d: d, cx: cx, cy: cy };
      return;
    }
    if (!act) return;
    if (act.kind === 'pan') { panX = act.px + e.clientX - act.x; panY = act.py + e.clientY - act.y; applyZoom(); return; }
    if (act.kind === 'move') {
      var p = toLocal(e, act.el.parentNode);
      var dx = p.x - act.start.x, dy = p.y - act.start.y;
      if (!act.moved && Math.hypot(dx, dy) * zoom < 4) return;
      act.moved = true; moveBy(act.el, act.snap, dx, dy); drawUi(); return;
    }
    if (act.kind === 'resize') { resize(act.el, act.snap, toLocal(e, act.el.parentNode), act); drawUi(); return; }
    if (act.kind === 'frame') {
      var fq = toLocal(e, svg), fs = act.start, f = act.el;
      f.setAttribute('x', r2(Math.min(fs.x, fq.x))); f.setAttribute('y', r2(Math.min(fs.y, fq.y)));
      f.setAttribute('width', r2(Math.max(1, Math.abs(fq.x - fs.x)))); f.setAttribute('height', r2(Math.max(1, Math.abs(fq.y - fs.y))));
      return;
    }
    if (act.kind === 'draw') {
      var q = toLocal(e, act.space), s = act.start, el = act.el;
      if (el.nodeName === 'rect') {
        el.setAttribute('x', r2(Math.min(s.x, q.x))); el.setAttribute('y', r2(Math.min(s.y, q.y)));
        el.setAttribute('width', r2(Math.max(1, Math.abs(q.x - s.x)))); el.setAttribute('height', r2(Math.max(1, Math.abs(q.y - s.y))));
      } else if (el.nodeName === 'ellipse') {
        el.setAttribute('cx', r2((s.x + q.x) / 2)); el.setAttribute('cy', r2((s.y + q.y) / 2));
        el.setAttribute('rx', r2(Math.max(1, Math.abs(q.x - s.x) / 2))); el.setAttribute('ry', r2(Math.max(1, Math.abs(q.y - s.y) / 2)));
      } else if (el.nodeName === 'line') {
        el.setAttribute('x2', r2(q.x)); el.setAttribute('y2', r2(q.y));
      } else if (el.nodeName === 'path') {
        var last = act.points[act.points.length - 1];
        if (Math.hypot(q.x - last.x, q.y - last.y) * zoom >= 3) {
          act.points.push(q);
          el.setAttribute('d', el.getAttribute('d') + ' L' + r2(q.x) + ' ' + r2(q.y));
        }
      }
    }
  });

  function end(e) {
    delete pointers[e.pointerId];
    if (pinch) { if (Object.keys(pointers).length < 2) pinch = null; return; }
    if (!act) return;
    var done = act; act = null;
    if (done.kind === 'move' && done.moved) commit();
    if (done.kind === 'resize') commit();
    if (done.kind === 'draw' || done.kind === 'frame') { growViewBox(); applyZoom(); select(done.el); commit(); setTool('select'); }
  }
  stage.addEventListener('pointerup', end);
  stage.addEventListener('pointercancel', end);
  stage.addEventListener('wheel', function (e) { e.preventDefault(); var p = stagePoint(e); zoomAt(e.deltaY < 0 ? 1.1 : 0.9, p.x, p.y); }, { passive: false });
  window.addEventListener('resize', function () { if (svg && !manualZoom) fit(); else drawUi(); });

  function setTool(t) { tool = t; report('tool', t); }

  function ensureDefs() {
    var d = svg.querySelector('defs');
    if (!d) { d = document.createElementNS(NS, 'defs'); svg.insertBefore(d, svg.firstChild); }
    return d;
  }
  function setGradient(kind, c1, c2, angle) {
    if (!sel) return;
    var current = gradientInfo(sel), id;
    var m = /url\(\s*['"]?#(cfg[0-9]+)/.exec(attr(sel, 'fill'));
    var g = m ? svg.querySelector('#' + m[1]) : null;
    if (g && g.nodeName.toLowerCase() !== (kind === 'radial' ? 'radialgradient' : 'lineargradient')) { g.parentNode.removeChild(g); g = null; }
    if (!g) {
      do { id = 'cfg' + (++seq); } while (svg.querySelector('#' + id));
      g = document.createElementNS(NS, kind === 'radial' ? 'radialGradient' : 'linearGradient');
      g.setAttribute('id', id);
      ensureDefs().appendChild(g);
    }
    while (g.firstChild) g.removeChild(g.firstChild);
    if (kind !== 'radial') {
      var rad = angle * Math.PI / 180, cx = Math.cos(rad) / 2, cy = Math.sin(rad) / 2;
      g.setAttribute('x1', r2(0.5 - cx)); g.setAttribute('y1', r2(0.5 - cy)); g.setAttribute('x2', r2(0.5 + cx)); g.setAttribute('y2', r2(0.5 + cy));
    }
    [[0, c1], [1, c2]].forEach(function (s) { var st = document.createElementNS(NS, 'stop'); st.setAttribute('offset', s[0]); st.setAttribute('stop-color', s[1]); g.appendChild(st); });
    sel.style.removeProperty('fill');
    sel.setAttribute('fill', 'url(#' + g.getAttribute('id') + ')');
    commit(); select(sel);
  }

  window.cf = {
    load: function (text) { load(text, !!svg); },
    tool: setTool,
    defaults: function (json) { var d = JSON.parse(json); for (var k in d) defaults[k] = d[k]; },
    prop: function (name, value) {
      if (!sel) return;
      var bg = frameBg(sel);
      if (bg && name === 'fill') { bg.setAttribute('fill', value === '' ? 'none' : value); commit(); select(sel); return; }
      if (name === 'text') { sel.textContent = value; }
      else {
        if (sel.style) sel.style.removeProperty(name);
        if (value === '') sel.removeAttribute(name); else sel.setAttribute(name, value);
      }
      commit(); select(sel);
    },
    gradient: setGradient,
    remove: function () { if (!sel) return; var p = sel.parentNode; p.removeChild(sel); sel = null; select(null); commit(); },
    duplicate: function () {
      if (!sel) return;
      var c = sel.cloneNode(true); c.removeAttribute('id');
      sel.parentNode.insertBefore(c, sel.nextSibling);
      moveBy(c, snapshot(c), 10 / Math.max(zoom, 0.01) * 2, 10 / Math.max(zoom, 0.01) * 2);
      select(c); commit();
    },
    order: function (where) {
      if (!sel) return;
      var p = sel.parentNode;
      if (where === 'front') p.appendChild(sel);
      if (where === 'back') { var first = p.firstElementChild; while (first && first.nodeName.toLowerCase() === 'defs') first = first.nextElementSibling; p.insertBefore(sel, first); }
      if (where === 'up' && sel.nextElementSibling) p.insertBefore(sel.nextElementSibling, sel);
      if (where === 'down' && sel.previousElementSibling && sel.previousElementSibling.nodeName.toLowerCase() !== 'defs') p.insertBefore(sel, sel.previousElementSibling);
      commit(); select(sel);
    },
    parent: function () { if (sel && sel.parentNode && sel.parentNode !== svg) select(sel.parentNode); },
    group: function () {
      if (!sel) return;
      var g = document.createElementNS(NS, 'g'); sel.parentNode.insertBefore(g, sel); g.appendChild(sel); select(g); commit();
    },
    zoomBy: function (f) { var r = stage.getBoundingClientRect(); zoomAt(f, r.width / 2, r.height / 2); },
    fit: fit,
    deselect: function () { select(null); },
    geom: setGeom,
    frames: function () { return JSON.stringify(frameInfo()); },
    frameSvg: function (i) { var f = svg.querySelectorAll('svg[data-frame]')[i]; return f ? standalone(f) : ''; },
    selectFrame: function (i) { var f = svg.querySelectorAll('svg[data-frame]')[i]; if (f) { select(f); var r = f.getBoundingClientRect(), s = stage.getBoundingClientRect(); panX += s.width / 2 - (r.left - s.left + r.width / 2); panY += s.height / 2 - (r.top - s.top + r.height / 2); applyZoom(); } },
    addFrame: function (name, w, h, fill) {
      var right = 0; frameInfo().forEach(function (f) { right = Math.max(right, f.x + f.w + 80); });
      var f = newFrame(name, right, 0, w, h, fill); growViewBox(); fit(); select(f); commit();
    },
    insertImage: function (href, w, h) {
      var target = (sel && sel.getAttribute('data-frame') !== null) ? sel : (sel && sel.closest ? sel.closest('svg[data-frame]') : null);
      if (!target || target === svg) target = svg.querySelector('svg[data-frame]') || svg;
      var box = target === svg ? vb() : { width: num(target.getAttribute('width'), w), height: num(target.getAttribute('height'), h) };
      var k = Math.min(1, box.width * 0.8 / w, box.height * 0.8 / h);
      var img = document.createElementNS(NS, 'image');
      img.setAttribute('href', href); img.setAttribute('width', r2(w * k)); img.setAttribute('height', r2(h * k));
      img.setAttribute('x', r2((box.width - w * k) / 2)); img.setAttribute('y', r2((box.height - h * k) / 2));
      img.setAttribute('preserveAspectRatio', 'xMidYMid meet');
      target.appendChild(img); select(img); commit();
    },
    insertSvg: function (text, name) {
      var doc = new DOMParser().parseFromString(text, 'image/svg+xml'), root = doc.documentElement;
      if (!root || root.nodeName.toLowerCase() !== 'svg' || doc.getElementsByTagName('parsererror').length) { report('error', 'SVG ist nicht lesbar'); return; }
      strip(root);
      var w = num(root.getAttribute('width'), 0), h = num(root.getAttribute('height'), 0);
      var v = (root.getAttribute('viewBox') || '').split(/[ ,]+/).map(parseFloat);
      if (!w && v.length === 4) w = v[2]; if (!h && v.length === 4) h = v[3]; w = w || 300; h = h || 300;
      var right = 0; frameInfo().forEach(function (f) { right = Math.max(right, f.x + f.w + 80); });
      var f = newFrame(name || 'Import', right, 0, w, h, 'none');
      var inner = document.importNode(root, true);
      inner.removeAttribute('x'); inner.removeAttribute('y'); inner.setAttribute('width', '100%'); inner.setAttribute('height', '100%');
      f.appendChild(inner); growViewBox(); fit(); select(f); commit();
    }
  };
  report('ready', '1');
})();
"""
}
