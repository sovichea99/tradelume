// No React here: the root layout is a server component.
export const THEME_KEY = "tradelume-theme";

/** Runs before the page is painted, so that it never flashes in the other theme. Keep it in line with apply(). */
export const THEME_SCRIPT = `try{var c=localStorage.getItem("${THEME_KEY}")||"dark",d=c==="system"?matchMedia("(prefers-color-scheme: dark)").matches:c!=="light";document.documentElement.classList.toggle("dark",d);document.documentElement.style.colorScheme=d?"dark":"light"}catch(e){document.documentElement.classList.add("dark")}`;
