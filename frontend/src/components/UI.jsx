import { useEffect, useRef, useState } from 'react'
import { AlertCircle, Check, ChevronLeft, ChevronRight, LoaderCircle } from 'lucide-react'

export function Button({ children, variant = 'primary', className = '', loading = false, ...props }) {
  return (
    <button {...props} className={`button button-${variant} ${className}`} disabled={loading || props.disabled}>
      {loading && <LoaderCircle className="spin" size={17} aria-hidden="true" />}
      {children}
    </button>
  )
}

export function FormField({ label, id, error, hint, className = '', children, ...props }) {
  return (
    <div className={`form-field ${className}`}>
      <label htmlFor={id}>{label}</label>
      {children || <input id={id} aria-invalid={Boolean(error)} aria-describedby={error ? `${id}-error` : hint ? `${id}-hint` : undefined} {...props} />}
      {hint && !error && <small id={`${id}-hint`} className="field-hint">{hint}</small>}
      {error && <small id={`${id}-error`} className="field-error">{error}</small>}
    </div>
  )
}

export function InlineAlert({ kind = 'info', children, className = '' }) {
  return <div className={`inline-alert alert-${kind} ${className}`} role={kind === 'error' ? 'alert' : 'status'}><AlertCircle size={18} />{children}</div>
}

export function LoadingState({ label = 'Loading…' }) {
  return <div className="loading-state" role="status"><LoaderCircle className="spin" size={22} /> <span>{label}</span></div>
}

export function EmptyState({ title, children, action }) {
  return <div className="empty-state"><div className="empty-icon"><Check size={23} /></div><h3>{title}</h3>{children && <p>{children}</p>}{action}</div>
}

export function PageTitle({ eyebrow, title, description, actions }) {
  return <div className="page-title"><div>{eyebrow && <span className="eyebrow">{eyebrow}</span>}<h1>{title}</h1>{description && <p>{description}</p>}</div>{actions && <div className="page-actions">{actions}</div>}</div>
}

export function ConfirmDialog({ title, description, confirmLabel = 'Confirm', onConfirm, onCancel, danger = false, busy = false }) {
  const dialogRef = useRef(null)
  const busyRef = useRef(busy)
  const cancelRef = useRef(onCancel)
  busyRef.current = busy
  cancelRef.current = onCancel

  useEffect(() => {
    const dialog = dialogRef.current
    const previousFocus = document.activeElement
    const focusable = () => [...dialog.querySelectorAll(
      'button:not([disabled]), a[href], input:not([disabled]), textarea:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])',
    )]
    focusable()[0]?.focus()

    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !busyRef.current) {
        event.preventDefault()
        cancelRef.current()
        return
      }
      if (event.key !== 'Tab') return
      const items = focusable()
      if (!items.length) return
      if (event.shiftKey && document.activeElement === items[0]) {
        event.preventDefault()
        items[items.length - 1].focus()
      } else if (!event.shiftKey && document.activeElement === items[items.length - 1]) {
        event.preventDefault()
        items[0].focus()
      }
    }

    dialog.addEventListener('keydown', handleKeyDown)
    return () => {
      dialog.removeEventListener('keydown', handleKeyDown)
      if (previousFocus?.isConnected) previousFocus.focus()
    }
  }, [])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) onCancel() }}>
      <section ref={dialogRef} className="confirm-dialog" role="alertdialog" aria-modal="true" aria-labelledby="confirm-title" aria-describedby="confirm-description">
        <h2 id="confirm-title">{title}</h2><p id="confirm-description">{description}</p>
        <div className="dialog-actions"><Button type="button" variant="subtle" disabled={busy} onClick={onCancel}>Cancel</Button><Button type="button" variant={danger ? 'danger' : 'primary'} loading={busy} onClick={onConfirm}>{confirmLabel}</Button></div>
      </section>
    </div>
  )
}

export function Pagination({ page, pageCount, onChange }) {
  if (pageCount <= 1) return null
  return (
    <nav className="pagination" aria-label="Pagination">
      <button type="button" className="button button-subtle button-small" disabled={page <= 1} aria-label="Previous page" onClick={() => onChange(page - 1)}><ChevronLeft size={17} /> Previous</button>
      <span>Page {page} of {pageCount}</span>
      <button type="button" className="button button-subtle button-small" disabled={page >= pageCount} aria-label="Next page" onClick={() => onChange(page + 1)}>Next <ChevronRight size={17} /></button>
    </nav>
  )
}

export function useConfirm() {
  const [dialog, setDialog] = useState(null)
  const confirm = (options) => new Promise((resolve) => setDialog({ ...options, resolve }))
  const close = (answer) => {
    dialog?.resolve(answer)
    setDialog(null)
  }
  const element = dialog && (
    <ConfirmDialog
      {...dialog}
      onCancel={() => close(false)}
      onConfirm={() => close(true)}
    />
  )
  return { confirm, dialog: element }
}

export function StatusBadge({ children }) {
  const name = String(children || 'unknown').toLowerCase().replace(/[^a-z0-9-]/g, '-')
  return <span className={`status-badge status-${name}`}>{children || 'Unknown'}</span>
}
