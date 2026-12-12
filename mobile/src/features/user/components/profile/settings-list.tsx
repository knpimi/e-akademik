import { View, StyleSheet } from "react-native";
import SettingsItem from "./settings-item";

const settingsItems = ["Kontakt z administracją", "Regulamin"];

export default function SettingsList() {
  return (
    <View style={styles.container}>
      {settingsItems.map((setting, index) => (
        <View key={setting}>
          <SettingsItem label={setting} />
          {index !== settingsItems.length - 1 && (
            <View style={styles.divider} />
          )}
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    borderRadius: 16,
    backgroundColor: "#ffffff",
    overflow: "hidden",
    flexDirection: "column",
  },
  divider: {
    height: 1,
    backgroundColor: "#e0e0e0",
  },
});
