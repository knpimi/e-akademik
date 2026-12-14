import { useEffect, useState } from "react";
import { Keyboard, LayoutAnimation, Platform } from "react-native";
import type { KeyboardEvent } from "react-native";

function animateToKeyboard(event: KeyboardEvent) {
  const duration = Platform.OS === "ios" ? 400 : event.duration || 250;
  const type =
    Platform.OS === "ios"
      ? LayoutAnimation.Types.easeInEaseOut
      : LayoutAnimation.Types.keyboard;

  LayoutAnimation.configureNext(
    LayoutAnimation.create(duration, type, LayoutAnimation.Properties.opacity),
  );
}

export function useKeyboardVisible() {
  const [height, setHeight] = useState(0);

  useEffect(() => {
    const showEvent =
      Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEvent =
      Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";

    const show = Keyboard.addListener(showEvent, (event) => {
      animateToKeyboard(event);
      setHeight(event.endCoordinates.height);
    });
    const hide = Keyboard.addListener(hideEvent, (event) => {
      animateToKeyboard(event);
      setHeight(0);
    });

    return () => {
      show.remove();
      hide.remove();
    };
  }, []);

  return { visible: height > 0, height };
}
