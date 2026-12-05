import { type ReactNode } from 'react';
import { Card } from './Card';

interface EmptyStateProps {
  icon: ReactNode;
  title: string;
  description: string;
  action?: ReactNode;
  className?: string;
}

export function EmptyState({ icon, title, description, action, className = '' }: EmptyStateProps) {
  return (
    <Card className={['text-center py-10 px-6 flex flex-col items-center gap-3', className].join(' ')}>
      <div className="h-12 w-12 rounded-2xl border border-divider bg-graphite text-brand flex items-center justify-center">
        {icon}
      </div>
      <div className="space-y-1 max-w-md">
        <h3 className="text-base font-bold text-ink-primary">{title}</h3>
        <p className="text-sm text-ink-secondary leading-relaxed">{description}</p>
      </div>
      {action && <div className="pt-2">{action}</div>}
    </Card>
  );
}
