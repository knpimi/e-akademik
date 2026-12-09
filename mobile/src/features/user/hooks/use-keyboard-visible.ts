import { useEffect, useState } from "react";
import { Keyboard, LayoutAnimation, Platform } from "react-native";
import type { KeyboardEvent } from "react-native";

function animateToKeyboard(event: KeyboardEvent) {
  LayoutAnimation.configureNext(
    LayoutAnimation.create(
      event.duration || 250,
      LayoutAnimation.Types.keyboard,
      LayoutAnimation.Properties.opacity,
    ),
  );
}

export function useKeyboardVisible() {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    const showEvent =
      Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEvent =
      Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";

    const show = Keyboard.addListener(showEvent, (event) => {
      animateToKeyboard(event);
      setVisible(true);
    });
    const hide = Keyboard.addListener(hideEvent, (event) => {
      animateToKeyboard(event);
      setVisible(false);
    });

    return () => {
      show.remove();
      hide.remove();
    };
  }, []);

  return visible;
}
