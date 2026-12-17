import type { ReactNode } from 'react';
import { BrandMark } from '../../shared/ui/BrandMark';
import styles from './AuthLayout.module.css';

interface AuthLayoutProps {
  title: string;
  subtitle?: string;
  children: ReactNode;
}

export function AuthLayout({ title, subtitle, children }: AuthLayoutProps) {
  return (
    <main className={styles.page}>
      <div className={styles.backdrop} aria-hidden="true" />
      <section className={styles.card} aria-labelledby="auth-title">
        <header className={styles.header}>
          <div className={styles.brand}>
            <BrandMark size={38} />
            <span className={styles.brandName}>NetLab</span>
          </div>
          <p className={styles.tagline}>Учебная платформа моделирования компьютерных сетей</p>
        </header>
        <div className={styles.body}>
          <h1 id="auth-title" className={styles.title}>
            {title}
          </h1>
          {subtitle && <p className={styles.subtitle}>{subtitle}</p>}
          {children}
        </div>
      </section>
    </main>
  );
}
