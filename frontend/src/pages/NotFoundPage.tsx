import { Button, Result } from "antd";
import { useNavigate } from "react-router-dom";

export function NotFoundPage() {
  const navigate = useNavigate();
  return (
    <div className="not-found">
      <Result
        status="404"
        title="Page introuvable"
        subTitle="Cette page n'existe pas ou n'est plus disponible."
        extra={
          <Button type="primary" onClick={() => navigate("/")}>
            Retour au tableau de bord
          </Button>
        }
      />
    </div>
  );
}
