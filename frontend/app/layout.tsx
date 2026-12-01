import type { Metadata, Viewport } from "next";
import { Bricolage_Grotesque, Geist_Mono, Hanken_Grotesk } from "next/font/google";

import { Backdrop } from "@/components/backdrop";
import { Providers } from "@/components/providers";

import "./globals.css";

const heading = Bricolage_Grotesque({ variable: "--font-bricolage", subsets: ["latin"], axes: ["opsz", "wdth"] });
const sans = Hanken_Grotesk({ variable: "--font-hanken", subsets: ["latin"] });
const mono = Geist_Mono({ variable: "--font-geist-mono", subsets: ["latin"] });

export const metadata: Metadata = {
  title: "Tradelume",
  description: "Record your trades, see daily profit and loss, and control risk next to a live chart.",
};

export const viewport: Viewport = { themeColor: "#0c2a1d", colorScheme: "dark", viewportFit: "cover" };

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en" className={`dark ${heading.variable} ${sans.variable} ${mono.variable} scroll-smooth bg-background antialiased motion-reduce:scroll-auto`}>
      <body className="min-h-dvh">
        <Backdrop />
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
