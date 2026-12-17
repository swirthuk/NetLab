-- Выполняется один раз при создании тома MySQL.
-- Пароли здесь не хранятся: пользователь и его пароль создаются образом
-- из переменных MYSQL_USER / MYSQL_PASSWORD.
CREATE DATABASE IF NOT EXISTS netlab_test
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

GRANT ALL PRIVILEGES ON netlab_test.* TO 'netlab'@'%';
FLUSH PRIVILEGES;
