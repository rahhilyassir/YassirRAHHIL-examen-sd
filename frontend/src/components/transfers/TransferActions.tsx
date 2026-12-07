import { useState } from "react";
import { App, Button, Form, Input, Modal, Space, Typography } from "antd";
import { CheckCircleOutlined, CloseCircleOutlined, StopOutlined } from "@ant-design/icons";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { cancelTransfer, executeTransfer, rejectTransfer } from "../../api/endpoints";
import type { Transfer } from "../../api/types";
import { useAuth } from "../../auth/AuthContext";
import { ApiErrorAlert } from "../ApiErrorAlert";

type ActionKind = "cancel" | "reject" | null;

export function TransferActions({
  transfer,
  onUpdated,
}: {
  transfer: Transfer;
  onUpdated: (transfer: Transfer) => void;
}) {
  const { hasRole } = useAuth();
  const { message, modal } = App.useApp();
  const queryClient = useQueryClient();
  const isCustomer = hasRole("CUSTOMER");
  const isOperator = hasRole("OPERATOR");
  const [action, setAction] = useState<ActionKind>(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<unknown>(null);

  const refresh = (updated: Transfer) => {
    queryClient.invalidateQueries({ queryKey: ["transfers"] });
    queryClient.setQueryData(["transfer", updated.id], updated);
    onUpdated(updated);
  };

  const execute = useMutation({
    mutationFn: () => executeTransfer(transfer.id),
    onSuccess: (updated) => {
      message.success("Virement exécuté (simulation).");
      setError(null);
      refresh(updated);
    },
    onError: (failure) => setError(failure),
  });

  const cancel = useMutation({
    mutationFn: (value: string) => cancelTransfer(transfer.id, value || undefined),
    onSuccess: (updated) => {
      message.success("Virement annulé.");
      setAction(null);
      setReason("");
      setError(null);
      refresh(updated);
    },
    onError: (failure) => setError(failure),
  });

  const reject = useMutation({
    mutationFn: (value: string) => rejectTransfer(transfer.id, value),
    onSuccess: (updated) => {
      message.success("Virement rejeté.");
      setAction(null);
      setReason("");
      setError(null);
      refresh(updated);
    },
    onError: (failure) => setError(failure),
  });

  if (transfer.status !== "PENDING") {
    return (
      <Typography.Text type="secondary">
        Ce virement est dans un état terminal. Aucune action supplémentaire n'est possible.
      </Typography.Text>
    );
  }

  const confirmExecute = () => {
    modal.confirm({
      title: "Exécuter ce virement ?",
      content:
        "Simulation uniquement : le statut passera à EXECUTED et aucun règlement bancaire réel ne sera effectué.",
      okText: "Exécuter la simulation",
      cancelText: "Annuler",
      onOk: () => execute.mutateAsync(),
    });
  };

  return (
    <Space orientation="vertical" size="middle" style={{ width: "100%" }}>
      <Space wrap>
        {isCustomer ? (
          <Button
            type="primary"
            icon={<CheckCircleOutlined />}
            loading={execute.isPending}
            onClick={confirmExecute}
          >
            Exécuter (simulation)
          </Button>
        ) : null}
        {isCustomer ? (
          <Button
            danger
            icon={<CloseCircleOutlined />}
            disabled={cancel.isPending}
            onClick={() => {
              setError(null);
              setReason("");
              setAction("cancel");
            }}
          >
            Annuler le virement
          </Button>
        ) : null}
        {isOperator ? (
          <Button
            icon={<StopOutlined />}
            disabled={reject.isPending}
            onClick={() => {
              setError(null);
              setReason("");
              setAction("reject");
            }}
          >
            Rejeter (opérateur)
          </Button>
        ) : null}
      </Space>
      {!isCustomer && !isOperator ? (
        <Typography.Text type="secondary">
          Votre profil ne dispose d'aucune action sur ce virement.
        </Typography.Text>
      ) : null}

      {error ? <ApiErrorAlert error={error} title="Action impossible" /> : null}

      <Modal
        title="Annuler le virement"
        open={action === "cancel"}
        onCancel={() => setAction(null)}
        onOk={() => cancel.mutate(reason)}
        okText="Confirmer l'annulation"
        okButtonProps={{ danger: true, loading: cancel.isPending }}
        cancelText="Retour"
      >
        <Form layout="vertical">
          <Form.Item label="Motif (facultatif)" htmlFor="cancel-reason">
            <Input.TextArea
              id="cancel-reason"
              rows={3}
              maxLength={255}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Changement d'avis"
            />
          </Form.Item>
        </Form>
      </Modal>

      <Modal
        title="Rejeter le virement (opérateur)"
        open={action === "reject"}
        onCancel={() => setAction(null)}
        onOk={() => {
          if (!reason.trim()) {
            setError(new Error("Un motif de rejet est obligatoire."));
            return;
          }
          reject.mutate(reason.trim());
        }}
        okText="Rejeter"
        okButtonProps={{ danger: true, loading: reject.isPending }}
        cancelText="Retour"
      >
        <Form layout="vertical">
          <Form.Item label="Motif du rejet" required htmlFor="reject-reason">
            <Input.TextArea
              id="reject-reason"
              rows={3}
              maxLength={255}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Contrôle de conformité"
            />
          </Form.Item>
        </Form>
        {error instanceof Error ? (
          <Typography.Text type="danger">{error.message}</Typography.Text>
        ) : null}
      </Modal>
    </Space>
  );
}
