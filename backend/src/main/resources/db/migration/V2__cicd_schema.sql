-- pipeline: CI/CD pipeline definition
CREATE TABLE IF NOT EXISTS pipeline (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name             VARCHAR(255) NOT NULL,
    repository       VARCHAR(500) NOT NULL,
    branch           VARCHAR(255) NOT NULL,
    jenkins_job_name VARCHAR(255),
    project_id       UUID REFERENCES project(id) ON DELETE SET NULL,
    status           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at       TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_pipeline_project ON pipeline(project_id);
CREATE INDEX IF NOT EXISTS idx_pipeline_status  ON pipeline(status);

-- pipeline_run: individual build executions
CREATE TABLE IF NOT EXISTS pipeline_run (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_id      UUID NOT NULL REFERENCES pipeline(id) ON DELETE CASCADE,
    build_number     INT NOT NULL,
    status           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    triggered_by     VARCHAR(255),
    commit_sha       VARCHAR(100),
    commit_message   TEXT,
    duration_seconds INT,
    stages_json      TEXT,
    log_url          VARCHAR(500),
    sonar_url        VARCHAR(500),
    started_at       TIMESTAMP,
    finished_at      TIMESTAMP,
    created_at       TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_pipeline_run_pipeline ON pipeline_run(pipeline_id);
CREATE INDEX IF NOT EXISTS idx_pipeline_run_status   ON pipeline_run(status);

-- deployment: environment deployments
CREATE TABLE IF NOT EXISTS deployment (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_id      UUID NOT NULL REFERENCES pipeline(id) ON DELETE CASCADE,
    pipeline_run_id  UUID REFERENCES pipeline_run(id) ON DELETE SET NULL,
    environment      VARCHAR(50) NOT NULL,
    version          VARCHAR(100) NOT NULL,
    deployed_by      VARCHAR(255),
    status           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    rolled_back_from VARCHAR(100),
    deployed_at      TIMESTAMP,
    created_at       TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_deployment_pipeline ON deployment(pipeline_id);
CREATE INDEX IF NOT EXISTS idx_deployment_env      ON deployment(environment);

-- pipeline_stage: individual stages within a pipeline run
CREATE TABLE IF NOT EXISTS pipeline_stage (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_run_id  UUID NOT NULL REFERENCES pipeline_run(id) ON DELETE CASCADE,
    name             VARCHAR(100) NOT NULL,
    stage_order      INT NOT NULL,
    status           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    duration_seconds INT,
    logs             TEXT,
    started_at       TIMESTAMP,
    finished_at      TIMESTAMP,
    created_at       TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_pipeline_stage_run ON pipeline_stage(pipeline_run_id);

-- release: versioned releases linked to a pipeline deployment
CREATE TABLE IF NOT EXISTS release (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_id        UUID NOT NULL REFERENCES pipeline(id) ON DELETE CASCADE,
    deployment_id      UUID REFERENCES deployment(id) ON DELETE SET NULL,
    version            VARCHAR(100) NOT NULL,
    release_name       VARCHAR(255),
    notes              TEXT,
    status             VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    released_by        VARCHAR(255),
    is_rollback_target BOOLEAN NOT NULL DEFAULT FALSE,
    released_at        TIMESTAMP,
    created_at         TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_release_pipeline ON release(pipeline_id);
CREATE INDEX IF NOT EXISTS idx_release_version  ON release(version);
