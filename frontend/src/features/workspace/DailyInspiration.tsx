import { StudioIcon } from '../../components/ui/StudioArt'
import { useEffect, useState } from 'react'
import { inspirationFor } from './dailyMessages'

export function DailyInspiration() {
  const [message, setMessage] = useState(() => inspirationFor(new Date()))
  useEffect(() => {
    let timer: number
    function refresh() {
      window.clearTimeout(timer)
      const now = new Date()
      setMessage(inspirationFor(now))
      const midnight = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1)
      timer = window.setTimeout(refresh, midnight.getTime() - now.getTime())
    }
    refresh()
    window.addEventListener('focus', refresh)
    window.addEventListener('pageshow', refresh)
    document.addEventListener('visibilitychange', refresh)
    return () => {
      window.clearTimeout(timer)
      window.removeEventListener('focus', refresh)
      window.removeEventListener('pageshow', refresh)
      document.removeEventListener('visibilitychange', refresh)
    }
  }, [])
  return <aside aria-labelledby="inspiration-title" className="inspiration">
    <div><h2 id="inspiration-title"><StudioIcon name="spark" />Daily Inspiration</h2><p key={message}>{message}</p></div>
  </aside>
}
