import { useEffect, useLayoutEffect, useState, type RefObject } from "react";

/**
 * Covers the page with the element and, where the browser can, hides the browser itself. iPhones can't,
 * so there the element only covers the page. The whole document goes full screen, so that menus still show.
 */
export function useFullScreen(element: RefObject<HTMLElement | null>): [boolean, (on: boolean) => void] {
  const [full, setFull] = useState(false);

  useEffect(() => {
    if (!full) return;
    let left = false;
    document.documentElement
      .requestFullscreen?.()
      .then(() => {
        if (left) void leave();
      })
      .catch(() => {
        // Not allowed. Covering the page is enough.
      });
    const onChange = () => {
      if (!document.fullscreenElement) setFull(false);
    };
    document.addEventListener("fullscreenchange", onChange);
    const overflow = document.documentElement.style.overflow;
    document.documentElement.style.overflow = "hidden";
    const covered = coverRest(element.current);
    return () => {
      left = true;
      document.removeEventListener("fullscreenchange", onChange);
      document.documentElement.style.overflow = overflow;
      covered.forEach((rest) => (rest.inert = false));
      void leave();
    };
  }, [full, element]);

  // Next.js keeps hidden pages in memory. Coming back must not cover the page again.
  useLayoutEffect(() => () => setFull(false), []);

  return [full, setFull];
}

/** What lies underneath must not be reachable with the keyboard. */
function coverRest(element: HTMLElement | null): HTMLElement[] {
  const covered: HTMLElement[] = [];
  for (let node = element; node && node !== document.body; node = node.parentElement) {
    for (const sibling of node.parentElement?.children ?? []) {
      if (sibling === node || !(sibling instanceof HTMLElement) || sibling.inert || sibling.tagName === "SCRIPT") continue;
      sibling.inert = true;
      covered.push(sibling);
    }
  }
  return covered;
}

async function leave() {
  try {
    if (document.fullscreenElement) await document.exitFullscreen();
  } catch {
    // Already left.
  }
}
