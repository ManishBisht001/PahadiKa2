import Icon from './Icon';

type StatePanelProps =
  | { kind: 'loading'; title: string; detail?: string }
  | { kind: 'empty'; title: string; detail: string }
  | { kind: 'error'; title: string; detail: string };

export default function StatePanel(props: StatePanelProps) {
  const isError = props.kind === 'error';

  return (
    <section className={`state-panel state-panel--${props.kind}`} role={isError ? 'alert' : 'status'}>
      <div className="state-panel__mark" aria-hidden="true">
        {props.kind === 'loading' ? <span className="loading-dot" /> : <Icon name={isError ? 'shield' : 'book'} size={22} />}
      </div>
      <div>
        <h3>{props.title}</h3>
        {props.detail && <p>{props.detail}</p>}
      </div>
    </section>
  );
}

