import type { Metadata, Viewport } from "next";
import { Bricolage_Grotesque, Geist_Mono, Hanken_Grotesk } from "next/font/google";

import { Backdrop } from "@/components/backdrop";
import { Providers } from "@/components/providers";
import { THEME_SCRIPT } from "@/lib/theme-script";

import "./globals.css";

const heading = Bricolage_Grotesque({ variable: "--font-bricolage", subsets: ["latin"], axes: ["opsz", "wdth"] });
const sans = Hanken_Grotesk({ variable: "--font-hanken", subsets: ["latin"] });
const mono = Geist_Mono({ variable: "--font-geist-mono", subsets: ["latin"] });

export const metadata: Metadata = {
  title: "Tradelume",
  description: "Record your trades, see daily profit and loss, and control risk next to a live chart.",
};

export const viewport: Viewport = { themeColor: "#061a12", colorScheme: "dark light", viewportFit: "cover" };

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    // The script decides between dark and light before anything is painted, so React must not mind the difference.
    <html lang="en" suppressHydrationWarning className={`dark ${heading.variable} ${sans.variable} ${mono.variable} scroll-smooth bg-background antialiased motion-reduce:scroll-auto`}>
      <head>
        <script dangerouslySetInnerHTML={{ __html: THEME_SCRIPT }} />
      </head>
      <body className="min-h-dvh">
        <Backdrop />
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
