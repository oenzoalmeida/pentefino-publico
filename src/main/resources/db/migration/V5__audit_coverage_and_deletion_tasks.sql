-- Cobertura da analise de IA: quantos caracteres o texto extraido tinha no total e
-- quantos foram de fato enviados ao provedor (truncamento por limite configurado).
-- Nulos em auditorias anteriores a esta coluna.
ALTER TABLE audits ADD COLUMN input_chars_total INTEGER;
ALTER TABLE audits ADD COLUMN input_chars_analyzed INTEGER;

-- Tombstone duravel de exclusao de arquivos: pendencias de remocao no storage com
-- retry agendado ate a confirmacao, reconciliado pela aplicacao (DeletionService).
CREATE TABLE deletion_tasks (
  id UUID PRIMARY KEY,
  storage_key VARCHAR(512) NOT NULL,
  storage_backend VARCHAR(32) NOT NULL,
  attempts INTEGER NOT NULL DEFAULT 0,
  last_error VARCHAR(255),
  next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL,
  completed_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_deletion_tasks_pending ON deletion_tasks(completed_at, next_attempt_at);
