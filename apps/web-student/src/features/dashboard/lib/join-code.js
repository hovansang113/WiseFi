const VALID_JOIN_CODE_PATTERN = /^[A-Z0-9-]{4,20}$/
const PENDING_JOIN_STORAGE_KEY = 'wisefi.student.pendingJoinCode'

export const JOIN_ERROR_CODES = {
  EMPTY_CODE: 'EMPTY_CODE',
  INVALID_FORMAT: 'INVALID_FORMAT',
  CODE_NOT_FOUND: 'CODE_NOT_FOUND',
  ALREADY_JOINED: 'ALREADY_JOINED',
  CLASS_LOCKED: 'CLASS_LOCKED',
  STUDENT_NOT_ACTIVE: 'STUDENT_NOT_ACTIVE',
  UNAUTHORIZED: 'UNAUTHORIZED',
  FORBIDDEN: 'FORBIDDEN',
  NETWORK_ERROR: 'NETWORK_ERROR',
  SERVER_ERROR: 'SERVER_ERROR',
}

export function normalizeJoinCode(rawCode) {
  return String(rawCode ?? '').trim().toUpperCase()
}

export function validateJoinCode(rawCode) {
  const normalized = normalizeJoinCode(rawCode)
  if (!normalized) {
    return {
      valid: false,
      normalized: '',
      errorCode: JOIN_ERROR_CODES.EMPTY_CODE,
      message: 'Vui lòng nhập mã lớp do giáo viên cung cấp.',
    }
  }
  if (!VALID_JOIN_CODE_PATTERN.test(normalized)) {
    return {
      valid: false,
      normalized,
      errorCode: JOIN_ERROR_CODES.INVALID_FORMAT,
      message: 'Mã lớp không hợp lệ. Mã lớp gồm 4–20 ký tự chữ, số hoặc dấu gạch ngang (ví dụ: ENG-10A).',
    }
  }
  return {
    valid: true,
    normalized,
    errorCode: null,
    message: '',
  }
}

export function resolveJoinErrorCode(error) {
  if (error?.errorCode) return error.errorCode
  switch (error?.status) {
    case 0:
      return JOIN_ERROR_CODES.NETWORK_ERROR
    case 400:
      return JOIN_ERROR_CODES.INVALID_FORMAT
    case 401:
      return JOIN_ERROR_CODES.UNAUTHORIZED
    case 403:
      return JOIN_ERROR_CODES.FORBIDDEN
    case 404:
      return JOIN_ERROR_CODES.CODE_NOT_FOUND
    case 409:
      return JOIN_ERROR_CODES.ALREADY_JOINED
    case 410:
    case 423:
      return JOIN_ERROR_CODES.CLASS_LOCKED
    default:
      return JOIN_ERROR_CODES.SERVER_ERROR
  }
}

export function getJoinClassErrorMessage(error) {
  const code = resolveJoinErrorCode(error)
  switch (code) {
    case JOIN_ERROR_CODES.EMPTY_CODE:
      return 'Vui lòng nhập mã lớp do giáo viên cung cấp.'
    case JOIN_ERROR_CODES.INVALID_FORMAT:
      return 'Mã lớp không hợp lệ. Vui lòng nhập 4–20 ký tự chữ, số hoặc dấu gạch ngang.'
    case JOIN_ERROR_CODES.CODE_NOT_FOUND:
      return 'Mã lớp không tồn tại. Vui lòng kiểm tra lại mã lớp với giáo viên phụ trách.'
    case JOIN_ERROR_CODES.ALREADY_JOINED:
      return 'Bạn đã tham gia lớp học này rồi.'
    case JOIN_ERROR_CODES.CLASS_LOCKED:
      return 'Lớp học này đã khóa hoặc hết hạn tham gia. Vui lòng liên hệ giáo viên phụ trách.'
    case JOIN_ERROR_CODES.FORBIDDEN:
    case JOIN_ERROR_CODES.STUDENT_NOT_ACTIVE:
      return 'Tài khoản hiện tại không có quyền tham gia lớp học.'
    case JOIN_ERROR_CODES.NETWORK_ERROR:
      return 'Không thể kết nối máy chủ. Vui lòng kiểm tra kết nối mạng và thử lại.'
    default:
      return 'Chưa thể tham gia lớp lúc này. Vui lòng thử lại sau.'
  }
}

export function savePendingJoinCode(rawCode) {
  const normalized = normalizeJoinCode(rawCode)
  if (!normalized || typeof window === 'undefined') return
  try {
    window.sessionStorage.setItem(PENDING_JOIN_STORAGE_KEY, normalized)
  } catch {
    // Ignore restricted sessionStorage environments.
  }
}

export function consumePendingJoinCode() {
  if (typeof window === 'undefined') return ''
  try {
    const stored = window.sessionStorage.getItem(PENDING_JOIN_STORAGE_KEY)
    if (stored) {
      window.sessionStorage.removeItem(PENDING_JOIN_STORAGE_KEY)
    }
    return normalizeJoinCode(stored)
  } catch {
    return ''
  }
}
