const STATUS_LABELS = {
  pending: 'Pending',
  matching: 'Matching',
  matched: 'Matched',
  fulfilled: 'Fulfilled',
  cancelled: 'Cancelled',
  expired: 'Expired',
}

const STATUS_MESSAGES = {
  pending: 'Waiting for donor responses. Find compatible donors or wait for a donor to respond. This request expires at the end of its needed-by date.',
  matching: 'Connection requests have been sent. This request expires at the end of its needed-by date if it is not fulfilled.',
  matched: 'One or more donors accepted. Confirm each donation only after it happens; the request is fulfilled automatically when all requested units are confirmed.',
  fulfilled: 'Closed: you marked this request as fulfilled.',
  cancelled: 'Closed: you cancelled this request.',
  expired: 'Expired after its needed-by date. It is closed to new donor connections.',
}

export function requestStatusLabel(status) {
  const normalized = String(status || '').toLowerCase()
  return STATUS_LABELS[normalized] || (normalized ? normalized[0].toUpperCase() + normalized.slice(1) : 'Unknown')
}

export function requestStatusMessage(status) {
  return STATUS_MESSAGES[String(status || '').toLowerCase()] || 'Check this request for the latest update.'
}
