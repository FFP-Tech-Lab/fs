import type { ChooseNativeFileOptions } from './types.js';

export type * from './types.js';

export function chooseNativeFile(options: ChooseNativeFileOptions): void {
  NativeModules.FileSystem.chooseNativeFile(
    { count: options.count, extension: options.extension },
    (err, res) => {
      if (err) {
        options.fail?.(err);
      } else if (res) {
        options.success?.(res);
      }
      options.complete?.();
    },
  );
}
