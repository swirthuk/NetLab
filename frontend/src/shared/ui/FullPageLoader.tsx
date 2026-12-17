import styles from './FullPageLoader.module.css';

interface FullPageLoaderProps {
  label?: string;
}

export function FullPageLoader({ label = 'Загрузка…' }: FullPageLoaderProps) {
  return (
    <div className={styles.wrapper} role="status" aria-live="polite">
      <span className={styles.spinner} aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}
