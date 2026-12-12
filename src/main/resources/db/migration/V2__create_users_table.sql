
CREATE TABLE app_user (
                          id UUID PRIMARY KEY,
                          username VARCHAR(50) NOT NULL UNIQUE,
                          password VARCHAR(255) NOT NULL,
                          role VARCHAR(30) NOT NULL DEFAULT 'REQUESTER',
                          created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                          CONSTRAINT app_user_role_known
                              CHECK (role IN ('REQUESTER', 'APPROVER'))
);
