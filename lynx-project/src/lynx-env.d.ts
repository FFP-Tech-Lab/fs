import type {
  ChooseNativeFileNativeOptions,
  ChooseNativeFileSuccess,
  FilePickerFail,
} from './chooseNativeFile/types.js';

declare module '@lynx-js/types' {
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type
  interface GlobalProps {
    /**
     * Define your global properties in this interface.
     * These types will be accessible through `lynx.__globalProps`.
     */
  }

  interface NativeModules {
    FileSystem: {
      chooseNativeFile(
        options: ChooseNativeFileNativeOptions,
        callback: (
          err: FilePickerFail | null,
          res: ChooseNativeFileSuccess | null,
        ) => void,
      ): void;
    };
  }
}

// This export makes the file a module
export {};
