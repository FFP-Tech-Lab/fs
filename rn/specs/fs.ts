import NativeFileSystem, { type ChooseNativeFileSuccess } from './NativeFileSystem';

export type FilePickerErrorCode = 9010001 | 9010002 | 9010003 | 9010004

export type FilePickerFail = {
  errCode: FilePickerErrorCode
  errMsg: string
}

export type ChooseNativeFileOptions = {
  count?: number
  extension?: string[]
  success?: (res: ChooseNativeFileSuccess) => void
  fail?: (err: FilePickerFail) => void
  complete?: () => void
}

const FILE_PICKER_MESSAGES: Record<FilePickerErrorCode, string> = {
  9010001: '已取消',
  9010002: '当前页面不可用',
  9010003: '文件复制失败',
  9010004: '没有符合类型的文件',
};

function toFail(error: unknown): FilePickerFail {
  const code = Number((error as { code?: unknown } | null)?.code);
  const errCode = (code in FILE_PICKER_MESSAGES ? code : 9010003) as FilePickerErrorCode;
  return { errCode, errMsg: FILE_PICKER_MESSAGES[errCode] };
}

function chooseNativeFile(options: ChooseNativeFileOptions): void {
  NativeFileSystem.chooseNativeFile({
    count: options.count,
    extension: options.extension,
  })
    .then(res => options.success?.(res), error => options.fail?.(toFail(error)))
    .finally(() => options.complete?.());
}

export default { chooseNativeFile };
