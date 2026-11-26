import { Link } from "react-router-dom";
import { Button } from "@/components/ui/Button";

export default function PlaceholderPage({ title, description }: { title: string; description: string }) {
  return (
    <div className="mx-auto max-w-3xl px-4 py-16 text-center sm:px-6 lg:px-8">
      <div className="rounded-3xl bg-surface-cream p-10 shadow-card">
        <h1 className="text-3xl font-bold text-text-primary">{title}</h1>
        <p className="mt-3 text-text-secondary">{description}</p>
        <div className="mt-6">
          <Link to="/">
            <Button variant="primary">Back to Home</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
