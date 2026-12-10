import { Button, StatusBar, StyleSheet, useColorScheme, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import FileSystem from './specs/fs';

function App() {
  const isDarkMode = useColorScheme() === 'dark';
  const onChooseFile = () => {
    FileSystem.chooseNativeFile({
      count: 1,
      extension: ['.pdf'],
      complete() {
        console.log('===trgger_complete');
      },
    });
  };

  return (
    <SafeAreaProvider>
      <StatusBar barStyle={isDarkMode ? 'light-content' : 'dark-content'} />
      <View style={styles.container}>
        <Button onPress={onChooseFile} title="choose pdf file" />
      </View>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: 'center',
  },
});

export default App;
