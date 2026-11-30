import './globals.css';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'PayPulse :: Institutional Settlement Engine',
  description: 'Enterprise Distributed Settlement Engine & IAM',
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en" className="dark">
      <body className="bg-slate-950 text-slate-100 min-h-screen antialiased">
        {children}
      </body>
    </html>
  );
}