import { useEffect, useRef, useState } from "react";
import { Alert, App, Avatar, Button, Card, Empty, Input, Space, Tag, Typography } from "antd";
import { MessageOutlined, SendOutlined, SafetyCertificateOutlined, UserOutlined } from "@ant-design/icons";
import { chat } from "../api/endpoints";
import type { ChatHistoryItem, ChatResponse } from "../api/types";
import { ApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { PageHeader } from "../components/PageHeader";

interface ChatEntry {
  id: string;
  role: "user" | "assistant";
  content: string;
  response?: ChatResponse;
}

const quickPrompts = [
  "Liste mes bénéficiaires",
  "Mes virements en attente",
  "Détail de mon dernier virement",
];

function newEntryId(): string {
  return typeof crypto !== "undefined" && "randomUUID" in crypto
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random()}`;
}

export function ChatPage() {
  const { session } = useAuth();
  const { message: notify } = App.useApp();
  const [entries, setEntries] = useState<ChatEntry[]>([
    {
      id: "welcome",
      role: "assistant",
      content:
        "Bonjour. Je suis l'assistant lecture seule de la banque POC. Je peux consulter vos bénéficiaires et vos virements via MCP. Je ne peux jamais créer, exécuter, annuler ou rejeter une opération.",
    },
  ]);
  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [entries, sending]);

  const send = async (raw: string) => {
    const text = raw.trim();
    if (!text || sending) {
      return;
    }
    const history: ChatHistoryItem[] = entries
      .filter((entry) => entry.id !== "welcome")
      .slice(-8)
      .map((entry) => ({ role: entry.role, content: entry.content }));
    setEntries((current) => [...current, { id: newEntryId(), role: "user", content: text }]);
    setDraft("");
    setSending(true);
    setError(null);
    try {
      const response = await chat(text, history);
      setEntries((current) => [
        ...current,
        { id: newEntryId(), role: "assistant", content: response.answer, response },
      ]);
      if (!response.ok) {
        notify.warning("L'assistant n'a pas pu récupérer toutes les données demandées.");
      }
    } catch (failure) {
      const detail =
        failure instanceof ApiError
          ? failure.message
          : "L'assistant est momentanément indisponible.";
      setError(detail);
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="page-stack chat-page">
      <PageHeader
        title="Assistant bancaire"
        subtitle="Lecture seule via MCP, limité à votre identité authentifiée."
        extra={<Tag color="cyan">Aucune capacité d'écriture</Tag>}
      />

      <Alert
        type="info"
        showIcon
        icon={<SafetyCertificateOutlined />}
        title="Périmètre de l'assistant"
        description="Les outils MCP appellent les API de lecture avec votre JWT. Les identifiants sont masqués et le modèle ne peut pas choisir un autre client."
      />

      <Card className="chat-card">
        <div className="chat-messages" role="log" aria-live="polite" aria-label="Conversation">
          {entries.map((entry) => (
            <div className={`chat-row ${entry.role}`} key={entry.id}>
              <Avatar
                icon={entry.role === "assistant" ? <MessageOutlined /> : <UserOutlined />}
                className="chat-avatar"
              />
              <div className="chat-bubble">
                <Typography.Text type="secondary" className="chat-author">
                  {entry.role === "assistant" ? "Assistant" : session?.customer.displayName ?? "Vous"}
                </Typography.Text>
                <div className="chat-text">{entry.content}</div>
                {entry.response ? (
                  <Space orientation="vertical" size={4} className="chat-meta">
                    <Space wrap size={4}>
                      <Tag color={entry.response.mode === "llm" ? "purple" : "default"}>
                        {entry.response.mode === "llm" ? "LLM" : "Mode déterministe"}
                      </Tag>
                      {entry.response.toolCalls.map((call, index) => (
                        <Tag key={`${call.name}-${index}`} color={call.ok ? "green" : "red"}>
                          {call.name}
                        </Tag>
                      ))}
                      {!entry.response.ok && entry.response.errorCode ? (
                        <Tag color="red">{entry.response.errorCode}</Tag>
                      ) : null}
                    </Space>
                    <Typography.Text type="secondary" className="disclaimer">
                      {entry.response.disclaimer}
                    </Typography.Text>
                  </Space>
                ) : null}
              </div>
            </div>
          ))}
          {sending ? (
            <div className="chat-row assistant">
              <Avatar icon={<MessageOutlined />} className="chat-avatar" />
              <div className="chat-bubble">
                <div className="chat-typing" aria-label="L'assistant rédige une réponse">
                  <span />
                  <span />
                  <span />
                </div>
              </div>
            </div>
          ) : null}
          {error ? <Alert type="error" showIcon title={error} className="chat-error" /> : null}
          {entries.length === 0 ? <Empty description="Commencez la conversation." /> : null}
          <div ref={endRef} />
        </div>

        <div className="chat-composer">
          <Space wrap size={[8, 8]} className="quick-prompts">
            {quickPrompts.map((prompt) => (
              <Button key={prompt} size="small" onClick={() => send(prompt)} disabled={sending}>
                {prompt}
              </Button>
            ))}
          </Space>
          <Input.TextArea
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            onPressEnter={(event) => {
              if (!event.shiftKey) {
                event.preventDefault();
                send(draft);
              }
            }}
            placeholder="Posez une question sur vos bénéficiaires ou vos virements…"
            autoSize={{ minRows: 2, maxRows: 5 }}
            maxLength={2000}
            disabled={sending}
            aria-label="Message pour l'assistant"
          />
          <div className="composer-actions">
            <Typography.Text type="secondary" className="small-text">
              Entrée pour envoyer · Maj+Entrée pour une nouvelle ligne
            </Typography.Text>
            <Button
              type="primary"
              icon={<SendOutlined />}
              onClick={() => send(draft)}
              loading={sending}
              disabled={!draft.trim()}
            >
              Envoyer
            </Button>
          </div>
        </div>
      </Card>
    </div>
  );
}
