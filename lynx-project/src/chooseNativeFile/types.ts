export type NativePickedFile = {
  name: string;
  path: string;
  size: number;
  mime: string;
};

export type ChooseNativeFileSuccess = {
  tempFiles: NativePickedFile[];
  tempFilePaths: string[];
  truncated: boolean;
};

export type FilePickerErrorCode = 9010001 | 9010002 | 9010003 | 9010004;

export type FilePickerFail = {
  errCode: FilePickerErrorCode;
  errMsg: string;
};

export type ChooseNativeFileNativeOptions = {
  count?: number;
  extension?: string[];
};

export type ChooseNativeFileOptions = ChooseNativeFileNativeOptions & {
  success?: (res: ChooseNativeFileSuccess) => void;
  fail?: (err: FilePickerFail) => void;
  complete?: () => void;
};
