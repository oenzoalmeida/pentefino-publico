-- Troca de senha obrigatória no primeiro acesso (padrão administrativo).
-- Aditiva: nenhuma coluna/dado existente é alterado ou removido.
ALTER TABLE users
  ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
