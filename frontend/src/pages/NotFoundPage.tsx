import { Link } from 'react-router-dom';
import { BrandMark } from '../shared/ui/BrandMark';
import styles from './NotFoundPage.module.css';

export function NotFoundPage() {
  return (
    <main className={styles.page}>
      <section className={styles.card}>
        <BrandMark size={48} />
        <p className={styles.code}>404</p>
        <h1>Страница не найдена</h1>
        <p className={styles.text}>
          Возможно, адрес указан с ошибкой или страница была перемещена.
        </p>
        <Link to="/" className={styles.link}>
          На главную
        </Link>
      </section>
    </main>
  );
}
