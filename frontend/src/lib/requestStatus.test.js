import { describe, expect, it } from 'vitest'
import { requestStatusLabel, requestStatusMessage } from './requestStatus'

describe('request status guidance', () => {
  it('uses readable labels for stored request statuses', () => {
    expect(requestStatusLabel('matched')).toBe('Matched')
    expect(requestStatusLabel('expired')).toBe('Expired')
  })

  it('explains that expired requests are closed to new connections', () => {
    expect(requestStatusMessage('expired')).toContain('closed to new donor connections')
  })
})
