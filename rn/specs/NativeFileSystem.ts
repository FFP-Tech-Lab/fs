import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';

export type NativePickedFile = {
  name: string
  path: string
  size: number
  mime: string
}

export type ChooseNativeFileSuccess = {
  tempFiles: NativePickedFile[]
  tempFilePaths: string[]
  truncated: boolean
}

export type ChooseNativeFileNativeOptions = {
  count?: number
  extension?: string[]
}

// Codegen does not allow function-typed properties inside object params,
// so the callbacks live in the JS wrapper (./fs.ts) and the native side returns a Promise.
// Rejections carry the numeric errCode (9010001..9010004) as the string `code`.
export interface Spec extends TurboModule {
  chooseNativeFile(options: ChooseNativeFileNativeOptions): Promise<ChooseNativeFileSuccess>
}

export default TurboModuleRegistry.getEnforcing<Spec>(
  'FileSystem',
);
