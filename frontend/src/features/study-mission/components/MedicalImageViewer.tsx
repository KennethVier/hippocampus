import { useEffect, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react'
import { Button } from '../../../components/ui'
import { registerPrivateClientCleanup } from '../../auth/clearPrivateClientState'
import './medicalImageViewer.css'

interface ImageProps {
  imageUrl: string
  source: string
  page: number | null
  caption: string | null
}

export function MedicalImageViewer(props: ImageProps) {
  const dialog = useRef<HTMLDialogElement>(null)
  const opener = useRef<HTMLButtonElement>(null)
  const [expanded, setExpanded] = useState(false)
  const [cleared, setCleared] = useState(false)
  useEffect(() => registerPrivateClientCleanup(() => {
    dialog.current?.close()
    setCleared(true)
  }), [])
  if (cleared) return null
  return (
    <figure className="medical-image">
      <ImageViewport key={props.imageUrl} imageUrl={props.imageUrl} />
      <figcaption>
        {props.caption && <p>{props.caption}</p>}
        {props.source}{props.page !== null && ` · Page ${props.page}`}
      </figcaption>
      <button className="ui-button ui-button-secondary" type="button" ref={opener} onClick={() => {
        dialog.current?.showModal()
        setExpanded(true)
      }}>Enlarge figure</button>
      <dialog ref={dialog} aria-label="Original source figure" onKeyDown={event => {
        if (event.key !== 'Tab') return
        const controls = event.currentTarget.querySelectorAll<HTMLElement>('button:enabled, [tabindex="0"]')
        const first = controls[0]
        const last = controls[controls.length - 1]
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault()
          last?.focus()
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault()
          first?.focus()
        }
      }} onClose={() => {
        setExpanded(false)
        opener.current?.focus()
      }}>
        <Button onClick={() => dialog.current?.close()}>Close figure</Button>
        {expanded && <ImageViewport key={props.imageUrl} imageUrl={props.imageUrl} />}
      </dialog>
    </figure>
  )
}

function ImageViewport({ imageUrl }: { imageUrl: string }) {
  const [zoom, setZoom] = useState(1)
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading')
  const [request, setRequest] = useState(0)
  const viewport = useRef<HTMLDivElement>(null)
  const drag = useRef<{ x: number; y: number; left: number; top: number } | null>(null)
  function changeZoom(step: number) { setZoom(value => Math.min(4, Math.max(1, value + step))) }
  function reset() {
    setZoom(1)
    viewport.current?.scrollTo(0, 0)
  }
  function keyboard(event: KeyboardEvent<HTMLDivElement>) {
    const moves: Record<string, [number, number]> = { ArrowLeft: [-60, 0], ArrowRight: [60, 0], ArrowUp: [0, -60], ArrowDown: [0, 60] }
    if (moves[event.key]) viewport.current?.scrollBy(...moves[event.key])
    else if (event.key === '+' || event.key === '=') changeZoom(0.5)
    else if (event.key === '-') changeZoom(-0.5)
    else if (event.key === '0') reset()
    else return
    event.preventDefault()
  }
  function startDrag(event: PointerEvent<HTMLDivElement>) {
    if (event.pointerType !== 'mouse' || event.button !== 0 || zoom === 1) return
    const view = event.currentTarget
    drag.current = { x: event.clientX, y: event.clientY, left: view.scrollLeft, top: view.scrollTop }
    view.setPointerCapture(event.pointerId)
  }
  return <div>
    <div className="medical-image-viewport" role="region" aria-label="Figure. Use arrow keys to pan, plus and minus to zoom, zero to reset."
      ref={viewport} tabIndex={0} onKeyDown={keyboard} onPointerDown={startDrag}
      onLostPointerCapture={() => { drag.current = null }}
      onPointerMove={event => {
        if (drag.current) event.currentTarget.scrollTo(drag.current.left + drag.current.x - event.clientX,
          drag.current.top + drag.current.y - event.clientY)
      }}>
      {status === 'loading' && <p role="status">Loading source figure…</p>}
      {status === 'error' && <p role="alert">Source figure unavailable. <button type="button"
        onClick={() => { setStatus('loading'); setRequest(value => value + 1) }}>Retry image</button></p>}
      <img key={request} hidden={status === 'error'} src={imageUrl} alt="Original source figure. Visual description unavailable."
        crossOrigin="use-credentials" referrerPolicy="no-referrer" draggable={false}
        style={{ width: `${zoom * 100}%` }} onLoad={() => setStatus('ready')} onError={() => setStatus('error')} />
    </div>
    <div className="medical-image-tools" role="group" aria-label="Figure controls">
      <button type="button" disabled={zoom <= 1} onClick={() => changeZoom(-0.5)}>Zoom out</button>
      <output aria-label="Zoom level">{Math.round(zoom * 100)}%</output>
      <button type="button" disabled={zoom >= 4} onClick={() => changeZoom(0.5)}>Zoom in</button>
      <button type="button" onClick={reset}>Reset view</button>
    </div>
  </div>
}
