import type { IChartApi } from "lightweight-charts";
import { useEffect, type RefObject } from "react";

import type { DrawingLayer, Grip } from "@/components/chart/drawing-layer";
import type { Drawing, Pixel } from "@/lib/price/drawings";

type Options = {
  container: RefObject<HTMLElement | null>;
  chart: RefObject<IChartApi | null>;
  layer: RefObject<DrawingLayer | null>;
  drawings: Drawing[];
  /** Not while a new line is drawn. */
  enabled: boolean;
  onSelect: (drawing: Drawing | null) => void;
  onChange: (before: Drawing, after: Drawing) => void;
};

type Drag = { pointer: number; grip: Grip; before: Drawing; after: Drawing; start: Pixel; moved: boolean };

/** Lines can be selected and dragged. Everything else on the chart still belongs to the library. */
export function useLineEditing({ container, chart, layer, drawings, enabled, onSelect, onChange }: Options) {
  useEffect(() => {
    const element = container.current;
    if (!element || !enabled) return;
    let drag: Drag | null = null;

    const pixelOf = ({ clientX, clientY }: { clientX: number; clientY: number }): Pixel => {
      const { left, top } = element.getBoundingClientRect();
      return { x: clientX - left, y: clientY - top };
    };
    const limits = () => ({ width: chart.current?.timeScale().width() ?? 0, height: chart.current?.panes()[0]?.getHeight() ?? 0 });
    const inPane = ({ x, y }: Pixel) => {
      const { width, height } = limits();
      return x >= 0 && y >= 0 && x <= width && y <= height;
    };
    const gripAt = (event: PointerEvent) => {
      const pixel = pixelOf(event);
      return inPane(pixel) ? (layer.current?.grip(pixel, event.pointerType === "mouse" ? 1 : 2) ?? null) : null;
    };
    const point = (grip: Grip | null) => element.toggleAttribute("data-grip", grip !== null);
    const stop = () => {
      drag = null;
      layer.current?.setDrawings(drawings);
    };

    const onDown = (event: PointerEvent) => {
      if (drag || !event.isPrimary || event.button !== 0) return;
      const grip = gripAt(event);
      const before = grip ? drawings[grip.index] : undefined;
      if (!grip || !before) {
        if (inPane(pixelOf(event))) onSelect(null);
        return;
      }
      drag = { pointer: event.pointerId, grip, before, after: before, start: pixelOf(event), moved: false };
      element.setPointerCapture(event.pointerId);
      onSelect(before);
    };
    const onMove = (event: PointerEvent) => {
      if (!drag) {
        if (event.buttons === 0) point(gripAt(event));
        return;
      }
      if (event.pointerId !== drag.pointer) return;
      const { width, height } = limits();
      const raw = pixelOf(event);
      const pixel = { x: Math.min(Math.max(raw.x, 0), width), y: Math.min(Math.max(raw.y, 0), height) };
      // A click that trembles is not a move.
      if (!drag.moved && Math.hypot(pixel.x - drag.start.x, pixel.y - drag.start.y) < 4) return;
      drag.moved = true;
      const { before, grip } = drag;
      const after = layer.current?.moved(before, grip.part, drag.start, pixel);
      if (!after) return;
      drag.after = after;
      layer.current?.setDrawings(drawings.map((drawing) => (drawing === before ? after : drawing)));
    };
    const onUp = (event: PointerEvent) => {
      if (drag?.pointer !== event.pointerId) return;
      const { before, after, moved } = drag;
      drag = null;
      if (moved && after !== before) onChange(before, after);
    };
    const onCancel = (event: PointerEvent) => {
      if (drag?.pointer === event.pointerId) stop();
    };
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== "Escape" || !drag) return;
      // Only the move is undone.
      event.preventDefault();
      event.stopPropagation();
      stop();
    };
    // Otherwise the library would move the candles, and a phone would scroll the page.
    const keep = (event: Event) => {
      if (!drag) return;
      event.stopPropagation();
      if (event.cancelable) event.preventDefault();
    };

    const capture = { capture: true };
    const firm = { capture: true, passive: false };
    element.addEventListener("pointerdown", onDown, capture);
    element.addEventListener("pointermove", onMove, capture);
    element.addEventListener("pointerup", onUp, capture);
    element.addEventListener("pointercancel", onCancel, capture);
    element.addEventListener("mousedown", keep, firm);
    element.addEventListener("touchstart", keep, firm);
    element.addEventListener("touchmove", keep, firm);
    document.addEventListener("keydown", onKey, capture);
    return () => {
      element.removeEventListener("pointerdown", onDown, capture);
      element.removeEventListener("pointermove", onMove, capture);
      element.removeEventListener("pointerup", onUp, capture);
      element.removeEventListener("pointercancel", onCancel, capture);
      element.removeEventListener("mousedown", keep, firm);
      element.removeEventListener("touchstart", keep, firm);
      element.removeEventListener("touchmove", keep, firm);
      document.removeEventListener("keydown", onKey, capture);
      if (drag) stop();
      point(null);
    };
  }, [container, chart, layer, drawings, enabled, onSelect, onChange]);
}
