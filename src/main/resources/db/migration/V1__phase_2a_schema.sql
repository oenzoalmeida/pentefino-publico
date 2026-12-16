CREATE TABLE users (
  id UUID PRIMARY KEY,
  email VARCHAR(320) NOT NULL,
  email_normalized VARCHAR(320) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  status VARCHAR(32) NOT NULL CHECK (status IN ('PENDING_VERIFICATION','ACTIVE','DISABLED')),
  role VARCHAR(32) NOT NULL CHECK (role IN ('USER','ADMIN')),
  email_verified_at TIMESTAMP WITH TIME ZONE,
  password_changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE auth_tokens (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type VARCHAR(32) NOT NULL CHECK (type IN ('EMAIL_VERIFICATION','PASSWORD_RESET')),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  consumed_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_auth_tokens_user_type ON auth_tokens(user_id, type, consumed_at);
CREATE INDEX idx_auth_tokens_expiry ON auth_tokens(expires_at);

-- Conta individual (MVP): document/audit ownership is a direct user_id column.
-- Uma evolução futura para contas em equipe adicionaria uma tabela organizations/memberships
-- e trocaria user_id por owner_id (user ou org) sem alterar o restante do esquema.
CREATE TABLE documents (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id),
  original_filename VARCHAR(255) NOT NULL,
  storage_key VARCHAR(512) NOT NULL UNIQUE,
  storage_backend VARCHAR(32) NOT NULL,
  media_type VARCHAR(100) NOT NULL,
  size_bytes BIGINT NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 20971520),
  sha256 VARCHAR(64) NOT NULL,
  page_count INTEGER NOT NULL CHECK (page_count BETWEEN 1 AND 200),
  status VARCHAR(32) NOT NULL CHECK (status IN ('AVAILABLE','PURGED')),
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  purged_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  UNIQUE(id, user_id)
);
CREATE INDEX idx_documents_user_created ON documents(user_id, created_at DESC);
CREATE INDEX idx_documents_retention ON documents(status, expires_at);

-- Maquina de estados (fase 2A): CREATED -> QUEUED -> PROCESSING -> COMPLETED|FAILED
-- CREATED|QUEUED -> CANCELLED. Sem retry automatico e sem estados de exclusao em transito;
-- excluir uma auditoria remove a linha e tudo relacionado na mesma operacao (ver AuditService).
CREATE TABLE audits (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id),
  document_id UUID NOT NULL UNIQUE,
  idempotency_key UUID NOT NULL,
  status VARCHAR(32) NOT NULL CHECK (status IN ('CREATED','QUEUED','PROCESSING','COMPLETED','FAILED','CANCELLED')),
  failure_code VARCHAR(64),
  failure_message VARCHAR(500),
  provider VARCHAR(64),
  model VARCHAR(128),
  provider_request_id VARCHAR(255),
  prompt_version VARCHAR(32),
  input_tokens INTEGER NOT NULL DEFAULT 0,
  output_tokens INTEGER NOT NULL DEFAULT 0,
  finding_count INTEGER NOT NULL DEFAULT 0,
  started_at TIMESTAMP WITH TIME ZONE,
  completed_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  UNIQUE(user_id, idempotency_key),
  FOREIGN KEY(document_id, user_id) REFERENCES documents(id, user_id)
);
CREATE INDEX idx_audits_user_created ON audits(user_id, created_at DESC);
CREATE INDEX idx_audits_user_status ON audits(user_id, status, created_at DESC);

CREATE TABLE audit_findings (
  id UUID PRIMARY KEY,
  audit_id UUID NOT NULL REFERENCES audits(id) ON DELETE CASCADE,
  category VARCHAR(40) NOT NULL,
  severity VARCHAR(16) NOT NULL CHECK (severity IN ('INFO','LOW','MEDIUM','HIGH','CRITICAL')),
  title VARCHAR(200) NOT NULL,
  description VARCHAR(2000) NOT NULL,
  page_start INTEGER,
  page_end INTEGER,
  evidence VARCHAR(2000),
  recommendation VARCHAR(2000) NOT NULL,
  confidence NUMERIC(4,3) NOT NULL CHECK (confidence BETWEEN 0 AND 1),
  fingerprint VARCHAR(64) NOT NULL,
  sort_order INTEGER NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  UNIQUE(audit_id, fingerprint)
);
CREATE INDEX idx_findings_audit_sort ON audit_findings(audit_id, severity, sort_order);

-- Fila de processamento em background dentro da propria aplicacao (sem broker externo).
-- claimable() usa SELECT ... FOR UPDATE SKIP LOCKED, o que ja permite escalar para mais de
-- uma instancia da aplicacao no futuro sem trocar de mecanismo.
CREATE TABLE processing_jobs (
  id UUID PRIMARY KEY,
  audit_id UUID NOT NULL REFERENCES audits(id) ON DELETE CASCADE,
  job_type VARCHAR(32) NOT NULL CHECK (job_type IN ('PROCESS_AUDIT')),
  status VARCHAR(32) NOT NULL CHECK (status IN ('PENDING','RUNNING','SUCCEEDED','FAILED')),
  attempt_count INTEGER NOT NULL DEFAULT 0,
  available_at TIMESTAMP WITH TIME ZONE NOT NULL,
  locked_at TIMESTAMP WITH TIME ZONE,
  locked_by VARCHAR(128),
  heartbeat_at TIMESTAMP WITH TIME ZONE,
  last_error_code VARCHAR(64),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_jobs_available ON processing_jobs(status, available_at);
CREATE INDEX idx_jobs_audit_type ON processing_jobs(audit_id, job_type);
