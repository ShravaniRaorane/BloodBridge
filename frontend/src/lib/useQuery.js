import { useCallback, useEffect, useState } from 'react'

export function useQuery(loader, dependencies = [], { initialValue = null, enabled = true } = {}) {
  const [data, setData] = useState(initialValue)
  const [loading, setLoading] = useState(Boolean(enabled))
  const [error, setError] = useState('')
  const [revision, setRevision] = useState(0)
  const reload = useCallback(() => setRevision((value) => value + 1), [])

  useEffect(() => {
    let active = true
    if (!enabled) {
      setLoading(false)
      return () => { active = false }
    }
    setLoading(true)
    setError('')
    loader().then((result) => {
      if (active) setData(result)
    }).catch((failure) => {
      if (active) setError(failure)
    }).finally(() => {
      if (active) setLoading(false)
    })
    return () => { active = false }
  }, [...dependencies, revision, enabled])

  return { data, setData, loading, error, reload }
}
