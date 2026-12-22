import { describe, expect, it } from 'vitest'
import { getErrorMessage } from './client'

describe('getErrorMessage', () => {
  it('explains connectivity failures and authorization failures clearly', () => {
    expect(getErrorMessage({ code: 'ERR_NETWORK' }))
      .toBe('Unable to reach BloodBridge. Check your connection and try again.')
    expect(getErrorMessage({ response: { status: 403, data: { error: 'Forbidden' } } }))
      .toBe('You do not have permission to perform this action.')
  })

  it('preserves useful server validation messages', () => {
    expect(getErrorMessage({ response: { status: 409, data: { message: 'Request is already complete.' } } }))
      .toBe('Request is already complete.')
  })
})
