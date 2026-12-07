import { Alert, Space, Typography } from "antd";
import type { FormInstance } from "antd";
import { ApiError } from "../api/client";

export function ApiErrorAlert({ error, title = "Une erreur est survenue" }: { error: unknown; title?: string }) {
  if (!error) {
    return null;
  }
  const apiError = error instanceof ApiError ? error : null;
  return (
    <Alert
      type="error"
      showIcon
      title={title}
      description={
        <Space orientation="vertical" size={2}>
          <span>{apiError?.message ?? "Impossible de contacter le serveur."}</span>
          {apiError ? (
            <Typography.Text type="secondary" className="small-text">
              Code : {apiError.code}
              {apiError.correlationId ? ` · Référence : ${apiError.correlationId}` : ""}
            </Typography.Text>
          ) : null}
        </Space>
      }
    />
  );
}

export function applyApiFieldErrors(error: unknown, form: FormInstance): boolean {
  if (!(error instanceof ApiError)) {
    return false;
  }
  const fields = error.details?.fields;
  if (!fields || typeof fields !== "object") {
    return false;
  }
  const entries = Object.entries(fields);
  if (entries.length === 0) {
    return false;
  }
  form.setFields(entries.map(([name, message]) => ({ name, errors: [String(message)] })));
  return true;
}
